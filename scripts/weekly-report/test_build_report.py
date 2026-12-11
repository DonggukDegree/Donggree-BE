"""주간 리포트 판정 단위 테스트. python -m unittest discover -s scripts/weekly-report"""

import json
import os
import sys
import tempfile
import unittest
import datetime as dt

sys.path.insert(0, os.path.dirname(__file__))
import build_report as br  # noqa: E402

OPS = {
    "scalars": {
        "availability": 0.9989, "availability_prev": 0.9990, "error_budget_30d": 0.78, "data_days": 15.2,
        "latency_300ms": 0.97, "latency_300ms_prev": 0.96, "heavy_5s": 0.93, "p95_general": 0.12,
        "requests": 12000, "requests_prev": 10000, "tps_avg": 0.02, "tps_peak": 1.4,
        "pool_util_max": 0.4, "pool_util_avg": 0.05, "pool_pending_max": 0, "pool_timeouts": 0,
        "db_cache_hit": 0.999, "db_conn_util_max": 0.2, "heap_live_max": 0.5, "cpu_max": 0.3,
        "disk_free_min": 0.4, "restarts": 1, "error_logs": 3,
        "upload_success": 30, "upload_failure": 10, "mail_sent": 20, "mail_failed": 0,
        "login_success": 100, "login_failure": 1,
    },
    "vectors": {"slowest_endpoints": [{"method": "GET", "uri": "/api/places", "value": 0.8}], "top_5xx": []},
    "errors": {},
}
GA = {
    "skipped": None,
    "errors": {},
    "reports": {
        "overview": [
            {"dateRange": "this", "activeUsers": 100, "newUsers": 40, "sessions": 200, "engagedSessions": 110,
             "userEngagementDuration": 18000},
            {"dateRange": "prev", "activeUsers": 80, "newUsers": 50, "sessions": 160, "engagedSessions": 80},
        ],
        "active_users_by_day": [{"active1DayUsers": 10, "active7DayUsers": 90, "active28DayUsers": 300},
                                {"active1DayUsers": 20, "active7DayUsers": 100, "active28DayUsers": 310}],
        "events": [
            {"eventName": "onboarding_complete", "deviceCategory": "mobile", "totalUsers": 30, "eventCount": 30},
            {"eventName": "onboarding_complete", "deviceCategory": "desktop", "totalUsers": 10, "eventCount": 10},
            {"eventName": "pdf_upload_start", "deviceCategory": "mobile", "totalUsers": 5, "eventCount": 6},
            {"eventName": "pdf_upload_start", "deviceCategory": "desktop", "totalUsers": 8, "eventCount": 9},
            {"eventName": "pdf_upload", "deviceCategory": "desktop", "totalUsers": 9, "eventCount": 9},
            {"eventName": "graduation_report_complete", "deviceCategory": "desktop", "totalUsers": 8, "eventCount": 8},
            {"eventName": "place_select", "deviceCategory": "mobile", "totalUsers": 9, "eventCount": 30},
        ],
        "retention": [{"cohort": "w0", "cohortNthWeek": "0000", "cohortActiveUsers": 50},
                      {"cohort": "w0", "cohortNthWeek": "0001", "cohortActiveUsers": 3}],
        "channels": [{"sessionDefaultChannelGroup": "Direct", "activeUsers": 50}],
    },
}
GH = {
    "security": {"Donggree-FE": {"dependabot": {"high": 2}, "dependabot_new": 1, "code_scanning": {},
                                 "settings": {"secret_scanning": "disabled"}},
                 "Donggree-BE": {"dependabot": {}, "code_scanning": {}, "settings": {}}},
    "runs": {"Donggree-BE/uptime.yml": [{"conclusion": "success"}] * 999 + [{"conclusion": "failure"}],
             "Donggree-BE/db-backup.yml": [], "Donggree-FE/deploy.yml": [{"conclusion": "failure"}]},
    "errors": {},
}


def by_key(report):
    return {it["key"]: it for sec in report["sections"].values() for it in sec}


class BuildReport(unittest.TestCase):
    def build(self, ops=OPS, ga=GA, gh=GH):
        d = tempfile.mkdtemp()
        for name, data in (("ops.json", ops), ("ga.json", ga), ("github.json", gh)):
            if data is not None:
                with open(os.path.join(d, name), "w") as f:
                    json.dump(data, f)
        return br.build(d, today=dt.date(2026, 12, 14))

    def test_grades(self):
        r = by_key(self.build())
        self.assertEqual(r["availability"]["status"], br.OK)
        self.assertIn("99.89%", r["availability"]["value"])
        self.assertIn("15일치", r["error_budget_30d"]["value"])
        self.assertEqual(r["heavy_5s"]["status"], br.ACT)
        self.assertEqual(r["upload"]["status"], br.ACT)  # 25% 실패
        self.assertEqual(r["external_uptime"]["status"], br.OK)  # 99.9%
        self.assertEqual(r["activation"]["status"], br.ACT)  # 8/40 = 20%
        self.assertIn("모바일 17%", r["mobile_gap"]["value"])
        self.assertEqual(r["retention"]["status"], br.WATCH)  # 3/50 = 6%
        self.assertEqual(r["security_Donggree-FE"]["status"], br.ACT)
        self.assertIn("secret_scanning", r["security_Donggree-FE"]["value"])
        self.assertEqual(r["Donggree-FE/deploy.yml"]["status"], br.ACT)
        self.assertEqual(r["Donggree-BE/db-backup.yml"]["status"], br.WATCH)

    def test_priorities_prefer_red(self):
        report = self.build()
        self.assertEqual(len(report["priorities"]), 3)
        self.assertTrue(all(p["status"] == br.ACT for p in report["priorities"]))

    def test_missing_sources_do_not_crash(self):
        report = self.build(ops=None, ga={"skipped": "GA_PROPERTY_ID·GA_SA_KEY 미설정", "reports": {}, "errors": {}},
                            gh=None)
        self.assertEqual(report["missing"], ["ops", "github"])
        self.assertEqual(by_key(report)["availability"]["status"], br.NA)
        payload = br.discord_payload(report, "https://example.invalid/run")
        self.assertEqual(len(payload["embeds"]), 3)
        self.assertIn("수집 실패", payload["content"])

    def test_discord_limits(self):
        payload = br.discord_payload(self.build())
        self.assertLessEqual(len(payload["content"]), 2000)
        self.assertTrue(all(len(e["description"]) <= 4096 for e in payload["embeds"]))
        self.assertLessEqual(sum(len(e["description"]) + len(e["title"]) for e in payload["embeds"]), 6000)


if __name__ == "__main__":
    unittest.main()
