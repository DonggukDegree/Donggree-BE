"""주간 리포트: GA4 Data API 로 지난 7일 제품 지표를 모은다.

필요 환경변수(GitHub 시크릿): GA_PROPERTY_ID(숫자 속성 ID), GA_SA_KEY(서비스 계정 JSON 키 전체).
서비스 계정은 GA 속성에 '뷰어' 권한만 준다. 없으면 건너뛰고 skipped 로 표시한다.
    pip install google-auth==2.40.3 requests==2.32.5
    python scripts/weekly-report/collect_ga.py out/ga.json
"""

import datetime as dt
import json
import os
import sys

API = "https://analyticsdata.googleapis.com/v1beta/properties/{pid}:runReport"
THIS_WEEK = {"startDate": "7daysAgo", "endDate": "yesterday", "name": "this"}
PREV_WEEK = {"startDate": "14daysAgo", "endDate": "8daysAgo", "name": "prev"}

# 활성화 흐름(가입 → 업로드 시작 → 업로드 성공 → 졸업 리포트)과 기능 채택에 쓰는 이벤트.
KEY_EVENTS = [
    "onboarding_complete",
    "login_success",
    "pdf_upload_start",
    "pdf_upload",
    "pdf_upload_failure",
    "graduation_report_complete",
    "place_select",
    "place_review_submit",
    "club_select",
    "club_favorite_toggle",
    "game_select",
    "mystery_completed",
    "fence_completed",
    "login_prompt_shown",
    "login_prompt_clicked",
]


# 실사용자 웹 성능(FE utils/analytics/webVitals.ts). 값(metric_value)은 반올림한 ms(CLS는 1000배)라
# 값별 건수로 분포를 받아 리포트에서 p75 를 계산한다. vital_page·metric_value 는 GA 맞춤 측정기준,
# lcp_* 는 맞춤 측정항목(ms)으로 등록돼 있어야 한다. 미등록이면 이 보고서만 실패로 남는다.
VITAL_EVENTS = ["web_vital_lcp", "web_vital_inp", "web_vital_cls", "web_vital_fcp", "web_vital_ttfb"]
LCP_PHASES = ["lcp_ttfb", "lcp_load_delay", "lcp_load_time", "lcp_render_delay"]


def rows(resp):
    dims = [h["name"] for h in resp.get("dimensionHeaders", [])]
    mets = [h["name"] for h in resp.get("metricHeaders", [])]
    out = []
    for r in resp.get("rows", []):
        item = {d: v["value"] for d, v in zip(dims, r.get("dimensionValues", []))}
        for m, v in zip(mets, r.get("metricValues", [])):
            try:
                item[m] = float(v["value"])
            except (TypeError, ValueError):
                item[m] = None
        out.append(item)
    return out


def cohort_weeks(today):
    # GA 주간 코호트는 일요일 시작. 2주 전 일~토에 처음 온 사용자가 그다음 주(일~토)에 돌아왔는지 본다.
    last_sat = today - dt.timedelta(days=(today.weekday() + 2) % 7 or 7)
    start = last_sat - dt.timedelta(days=13)
    end = start + dt.timedelta(days=6)
    return start.isoformat(), end.isoformat()


REPORTS = {
    "overview": {
        "dateRanges": [THIS_WEEK, PREV_WEEK],
        "metrics": [
            {"name": n}
            for n in (
                "activeUsers",
                "newUsers",
                "sessions",
                "engagedSessions",
                "userEngagementDuration",
                "screenPageViews",
            )
        ],
    },
    "active_users_by_day": {
        "dateRanges": [THIS_WEEK],
        "dimensions": [{"name": "date"}],
        "metrics": [{"name": "active1DayUsers"}, {"name": "active7DayUsers"}, {"name": "active28DayUsers"}],
        "orderBys": [{"dimension": {"dimensionName": "date"}}],
    },
    "channels": {
        "dateRanges": [THIS_WEEK],
        "dimensions": [{"name": "sessionDefaultChannelGroup"}],
        "metrics": [{"name": "activeUsers"}, {"name": "sessions"}, {"name": "engagementRate"}],
        "orderBys": [{"metric": {"metricName": "activeUsers"}, "desc": True}],
        "limit": 8,
    },
    "devices": {
        "dateRanges": [THIS_WEEK],
        "dimensions": [{"name": "deviceCategory"}],
        "metrics": [{"name": "activeUsers"}, {"name": "engagementRate"}],
    },
    "events": {
        "dateRanges": [THIS_WEEK, PREV_WEEK],
        "dimensions": [{"name": "eventName"}, {"name": "deviceCategory"}],
        "metrics": [{"name": "eventCount"}, {"name": "totalUsers"}],
        "dimensionFilter": {"filter": {"fieldName": "eventName", "inListFilter": {"values": KEY_EVENTS}}},
        "limit": 500,
    },
    "web_vitals": {
        "dateRanges": [THIS_WEEK],
        "dimensions": [
            {"name": "eventName"},
            {"name": "deviceCategory"},
            {"name": "customEvent:vital_page"},
            {"name": "customEvent:metric_value"},
        ],
        "metrics": [{"name": "eventCount"}],
        "dimensionFilter": {"filter": {"fieldName": "eventName", "inListFilter": {"values": VITAL_EVENTS}}},
        "limit": 10000,
    },
    "lcp_phases": {
        "dateRanges": [THIS_WEEK],
        "dimensions": [{"name": "deviceCategory"}, {"name": "customEvent:vital_page"}],
        "metrics": [{"name": "eventCount"}] + [{"name": f"customEvent:{n}"} for n in LCP_PHASES],
        "dimensionFilter": {"filter": {"fieldName": "eventName", "stringFilter": {"value": "web_vital_lcp"}}},
        "limit": 500,
    },
}


def cohort_request(today):
    start, end = cohort_weeks(today)
    return {
        "dimensions": [{"name": "cohort"}, {"name": "cohortNthWeek"}],
        "metrics": [{"name": "cohortActiveUsers"}],
        "cohortSpec": {
            "cohorts": [{"name": "w0", "dimension": "firstSessionDate", "dateRange": {"startDate": start, "endDate": end}}],
            "cohortsRange": {"granularity": "WEEKLY", "startOffset": 0, "endOffset": 1},
        },
    }, (start, end)


def main(out_path):
    pid, key = os.environ.get("GA_PROPERTY_ID"), os.environ.get("GA_SA_KEY")
    result = {"skipped": None, "reports": {}, "errors": {}}
    if not pid or not key:
        result["skipped"] = "GA_PROPERTY_ID·GA_SA_KEY 미설정"
    else:
        from google.auth.transport.requests import AuthorizedSession
        from google.oauth2 import service_account

        creds = service_account.Credentials.from_service_account_info(
            json.loads(key), scopes=["https://www.googleapis.com/auth/analytics.readonly"]
        )
        session = AuthorizedSession(creds)
        url = API.format(pid=pid)
        requests_ = dict(REPORTS)
        cohort_body, cohort_range = cohort_request(dt.date.today())
        requests_["retention"] = cohort_body
        result["cohort_range"] = cohort_range
        for name, body in requests_.items():
            try:
                res = session.post(url, json=body, timeout=60)
                if res.status_code != 200:
                    raise RuntimeError(f"HTTP {res.status_code}: {res.text[:200]}")
                result["reports"][name] = rows(res.json())
            except Exception as e:  # noqa: BLE001 — 보고서 하나 실패로 전체를 버리지 않는다
                result["errors"][name] = str(e)[:300]
    os.makedirs(os.path.dirname(out_path) or ".", exist_ok=True)
    with open(out_path, "w", encoding="utf-8") as f:
        json.dump(result, f, ensure_ascii=False, indent=2)
    print(f"GA: 보고서 {len(result['reports'])}개, 실패 {len(result['errors'])}개, 건너뜀 {result['skipped']}")


if __name__ == "__main__":
    main(sys.argv[1] if len(sys.argv) > 1 else "out/ga.json")
