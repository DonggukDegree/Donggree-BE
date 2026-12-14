"""주간 리포트: 수집한 JSON(운영·GA·GitHub)을 판정해 디스코드 메시지·마크다운·JSON 으로 만든다.

    python scripts/weekly-report/build_report.py out/   # out/ops.json·ga.json·github.json → out/report.{json,md}
    DISCORD_WEEKLY_WEBHOOK_URL=... python scripts/weekly-report/build_report.py out/ --post

판정 기준(🟢 정상 · 🟡 지켜보기 · 🔴 손볼 것)은 아래 표에 모아 둔다. 기준을 바꾸면 test_build_report.py 도 고친다.
수집이 안 된 값은 "—"로 두고 판정하지 않는다. 해석·우선순위 판단은 로컬 AI(donggree-weekly-report 스킬)가 report.json 으로 덧붙인다.
"""

import argparse
import datetime as dt
import http.client
import json
import os
import re
import sys
import urllib.error
import urllib.parse
import urllib.request

OK, WATCH, ACT, NA = "🟢", "🟡", "🔴", "⚪"


def load(path):
    try:
        with open(path, encoding="utf-8") as f:
            return json.load(f)
    except (OSError, ValueError):
        return None


def ratio(a, b):
    return None if a is None or not b else a / b


def grade(value, good, watch, higher_is_better=True):
    """good·watch 경계로 판정. higher_is_better=False 면 작을수록 좋음."""
    if value is None:
        return NA
    if higher_is_better:
        return OK if value >= good else WATCH if value >= watch else ACT
    return OK if value <= good else WATCH if value <= watch else ACT


def pct(v, digits=1):
    return "—" if v is None else f"{v * 100:.{digits}f}%"


def num(v, digits=0):
    return "—" if v is None else f"{v:,.{digits}f}"


def delta(cur, prev, as_pct=False):
    if cur is None or prev is None:
        return ""
    if as_pct:
        return f" (지난주 {pct(prev, 2)})"
    if not prev:
        return ""
    change = (cur - prev) / prev
    return f" (지난주 대비 {'+' if change >= 0 else ''}{change * 100:.0f}%)"


def item(key, label, status, value, meaning, action=None):
    return {"key": key, "label": label, "status": status, "value": value, "meaning": meaning, "action": action}


# ---------------------------------------------------------------------------
# 운영(SLO·포화도·핵심 기능)
# ---------------------------------------------------------------------------
def ops_items(ops):
    s = (ops or {}).get("scalars", {})
    g = s.get
    up_s, up_f = g("upload_success"), g("upload_failure")
    mail_s, mail_f = g("mail_sent"), g("mail_failed")
    login_s, login_f = g("login_success"), g("login_failure")
    upload_fail = ratio(up_f, (up_s or 0) + (up_f or 0)) if up_s is not None else None
    mail_fail = ratio(mail_f, (mail_s or 0) + (mail_f or 0)) if mail_s is not None else None
    login_fail = ratio(login_f, (login_s or 0) + (login_f or 0)) if login_s is not None else None
    pool_status = grade(g("pool_util_max"), 0.7, 0.9, higher_is_better=False)
    if (g("pool_timeouts") or 0) > 0:
        pool_status = ACT
    elif (g("pool_pending_max") or 0) > 0 and pool_status == OK:
        pool_status = WATCH
    days = g("data_days")
    budget_note = f" ({days:.0f}일치 데이터로 계산)" if days is not None and days < 29 else ""
    return [
        item("availability", "가용성 (5xx 아닌 응답)", grade(g("availability"), 0.995, 0.99),
             pct(g("availability"), 2) + " · 목표 99.5%" + delta(g("availability"), g("availability_prev"), True),
             "서버가 처리하지 못한 요청을 뺀 비율. 정상 4xx(비로그인 401 등)는 성공으로 본다.",
             "실패 엔드포인트·오류 원인부터 확인"),
        item("error_budget_30d", "30일 오류 예산 남음", grade(g("error_budget_30d"), 0.5, 0),
             pct(g("error_budget_30d"), 0) + budget_note,
             "한 달에 허용되는 오류량(요청의 0.5%) 중 남은 비율. 0% 아래면 이번 달 목표 초과 — 기능 추가보다 안정화 먼저.",
             "새 기능 배포를 줄이고 반복 오류부터 수정"),
        item("latency_300ms", "일반 API 300ms 이내", grade(g("latency_300ms"), 0.95, 0.9),
             pct(g("latency_300ms")) + " · 목표 95%" + delta(g("latency_300ms"), g("latency_300ms_prev"), True)
             + f" · p95 {num((g('p95_general') or 0) * 1000) if g('p95_general') is not None else '—'}ms",
             "사용자가 '빠르다'고 느끼는 기준. 95%가 300ms 안이면 대부분 즉시 반응으로 체감.",
             "느린 엔드포인트 Top 5의 쿼리·N+1 확인"),
        item("heavy_5s", "무거운 API 5초 이내", grade(g("heavy_5s"), 0.99, 0.95),
             pct(g("heavy_5s")) + " · 목표 99%",
             "성적표 PDF 처리·리포트·사진 업로드. 5초를 넘으면 사용자가 멈춘 줄 알고 이탈한다.",
             "PDF 파싱·이미지 처리 시간 로그 확인"),
        item("external_uptime", "외부 접속 성공률", NA, "—",
             "GitHub 서버에서 10분마다 donggree.site·API를 열어 본 결과. 홈서버 인터넷·Caddy·Cloudflare 장애까지 포함."),
        item("tps", "트래픽 (TPS)", NA,
             f"평균 {num(g('tps_avg'), 3)} · 최대 {num(g('tps_peak'), 2)} 요청/초 · 주간 {num(g('requests'))}건"
             + delta(g("requests"), g("requests_prev")),
             "초당 처리 요청 수. 판정 대상이 아니라 아래 포화도 지표를 읽는 기준(트래픽이 늘 때 같이 나빠지는지)."),
        item("pool", "DB 커넥션 풀 점유율", pool_status,
             f"최대 {pct(g('pool_util_max'), 0)} · 평균 {pct(g('pool_util_avg'), 0)} · 대기 최대 {num(g('pool_pending_max'))} · 시간 초과 {num(g('pool_timeouts'))}",
             "앱이 DB 연결을 얼마나 꽉 쓰는지. 70%를 자주 넘으면 느린 쿼리나 연결을 오래 잡는 코드가 있다.",
             "느린 쿼리 Top 10·트랜잭션 범위 확인"),
        item("db_cache_hit", "DB 캐시 히트율", grade(g("db_cache_hit"), 0.99, 0.95),
             pct(g("db_cache_hit"), 2),
             "DB가 디스크 대신 메모리에서 바로 읽은 비율. 99% 미만이면 인덱스 누락·큰 테이블 전체 스캔 의심.",
             "pg_stat_statements 상위 쿼리의 실행 계획 확인"),
        item("db_conn", "DB 서버 연결 점유율", grade(g("db_conn_util_max"), 0.8, 0.9, higher_is_better=False),
             f"최대 {pct(g('db_conn_util_max'), 0)}",
             "PostgreSQL 최대 연결 수 대비 사용 중인 연결. 80%를 넘으면 새 연결이 거절될 수 있다."),
        item("heap", "GC 후 힙 사용률", grade(g("heap_live_max"), 0.8, 0.9, higher_is_better=False),
             f"최대 {pct(g('heap_live_max'), 0)} · CPU 최대 {pct(g('cpu_max'), 0)}",
             "GC 뒤에도 남는 메모리. 계속 오르면 메모리 누수, 90% 근처면 OOM 재시작 위험."),
        item("disk", "도커 디스크 여유", grade(g("disk_free_min"), 0.15, 0.05),
             f"최저 {pct(g('disk_free_min'), 0)}", "디스크가 차면 DB 쓰기·배포가 멈춘다."),
        item("restarts", "백엔드 재시작", NA, f"{num(g('restarts'))}회 · ERROR 로그 {num(g('error_logs'))}건",
             "배포 횟수보다 많으면 비정상 종료(메모리 부족 등)."),
        item("upload", "성적표 제출 실패율", grade(upload_fail, 0.05, 0.15, higher_is_better=False),
             f"{pct(upload_fail)} (성공 {num(up_s)} · 실패 {num(up_f)})",
             "핵심 기능. 실패는 대부분 형식 오류·학과 미연결이지만 늘면 파서 변경 신호.",
             "오류 원인 추적 패널에서 실패 코드 분포 확인"),
        item("mail", "학교 이메일 발송 실패율", grade(mail_fail, 0.02, 0.1, higher_is_better=False),
             f"{pct(mail_fail)} (발송 {num(mail_s)} · 실패 {num(mail_f)})", "학생 인증 단계. 실패하면 인증을 못 한다.",
             "SMTP 실패 원인(한도·인증) 확인"),
        item("login", "카카오 로그인 실패율", grade(login_fail, 0.05, 0.15, higher_is_better=False),
             f"{pct(login_fail)} (성공 {num(login_s)} · 실패 {num(login_f)})", "로그인 실패는 가입 전환을 바로 깎는다.",
             "카카오 콜백 오류 코드 확인"),
    ]


# ---------------------------------------------------------------------------
# 제품(GA)
# ---------------------------------------------------------------------------
def ga_summary(ga):
    rep = (ga or {}).get("reports", {})
    ov = {r.get("dateRange", "this"): r for r in rep.get("overview", [])}
    this, prev = ov.get("this", {}), ov.get("prev", {})
    days = rep.get("active_users_by_day", [])
    dau = sum(d.get("active1DayUsers") or 0 for d in days) / len(days) if days else None
    wau = days[-1].get("active7DayUsers") if days else None
    mau = days[-1].get("active28DayUsers") if days else None
    ev = {}
    for r in rep.get("events", []):
        key = (r.get("eventName"), r.get("dateRange", "this"))
        e = ev.setdefault(key, {"users": 0.0, "count": 0.0, "mobile_users": 0.0, "desktop_users": 0.0})
        e["users"] += r.get("totalUsers") or 0
        e["count"] += r.get("eventCount") or 0
        if r.get("deviceCategory") in ("mobile", "tablet"):
            e["mobile_users"] += r.get("totalUsers") or 0
        elif r.get("deviceCategory") == "desktop":
            e["desktop_users"] += r.get("totalUsers") or 0

    def users(name, rng="this", field="users"):
        return ev.get((name, rng), {}).get(field) if rep.get("events") is not None else None

    ret = {r.get("cohortNthWeek"): r.get("cohortActiveUsers") for r in rep.get("retention", [])}
    week0, week1 = ret.get("0000"), ret.get("0001")
    return {
        "dau": dau, "wau": wau, "mau": mau,
        "active": this.get("activeUsers"), "active_prev": prev.get("activeUsers"),
        "new": this.get("newUsers"), "new_prev": prev.get("newUsers"),
        "engagement": ratio(this.get("engagedSessions"), this.get("sessions")),
        "engagement_prev": ratio(prev.get("engagedSessions"), prev.get("sessions")),
        "time_per_user": ratio(this.get("userEngagementDuration"), this.get("activeUsers")),
        "signup": users("onboarding_complete"),
        "upload_start": users("pdf_upload_start"),
        "upload_ok": users("pdf_upload"),
        "report_done": users("graduation_report_complete"),
        "report_done_prev": users("graduation_report_complete", "prev"),
        "signup_mobile": users("onboarding_complete", field="mobile_users"),
        "upload_start_mobile": users("pdf_upload_start", field="mobile_users"),
        "signup_desktop": users("onboarding_complete", field="desktop_users"),
        "upload_start_desktop": users("pdf_upload_start", field="desktop_users"),
        "map": users("place_select"), "club": users("club_select"), "game": users("game_select"),
        "prompt_shown": users("login_prompt_shown"), "prompt_clicked": users("login_prompt_clicked"),
        "w1_retention": ratio(week1, week0), "cohort_size": week0,
        "channels": rep.get("channels", []), "devices": rep.get("devices", []),
    }


def ga_items(ga):
    if not ga or ga.get("skipped"):
        return [item("ga", "GA 지표", NA, (ga or {}).get("skipped") or "수집 안 됨",
                     "GA_PROPERTY_ID·GA_SA_KEY 시크릿을 등록하면 다음 주부터 채워진다.")]
    m = ga_summary(ga)
    activation = ratio(m["report_done"], m["signup"])
    upload_success = ratio(m["upload_ok"], m["upload_start"])
    mobile_start = ratio(m["upload_start_mobile"], m["signup_mobile"])
    desktop_start = ratio(m["upload_start_desktop"], m["signup_desktop"])
    stickiness = ratio(m["wau"], m["mau"])
    return [
        item("active_users", "DAU · WAU · MAU", NA,
             f"DAU 평균 {num(m['dau'], 1)} · WAU {num(m['wau'])} · MAU {num(m['mau'])}",
             "하루·7일·28일 동안 한 번이라도 방문한 사람 수. 서비스 규모의 기본값."),
        item("new_users", "신규 사용자", NA, num(m["new"]) + delta(m["new"], m["new_prev"]),
             "이번 주 처음 온 사람. 홍보·검색 유입 효과를 본다."),
        item("stickiness", "재방문 빈도 (WAU÷MAU)", grade(stickiness, 0.4, 0.25),
             pct(stickiness, 0) + f" · DAU÷MAU {pct(ratio(m['dau'], m['mau']), 1)}",
             "한 달 이용자 중 이번 주에도 온 비율. 졸업 계산기는 매일 쓰는 앱이 아니라 DAU÷MAU보다 이 값이 맞다.",
             "게임·지도처럼 다시 올 이유를 홈에서 노출"),
        item("activation", "활성화율 (가입→졸업 리포트)", grade(activation, 0.5, 0.3),
             f"{pct(activation, 0)} (가입 {num(m['signup'])} → 리포트 {num(m['report_done'])})",
             "가입한 사람이 핵심 가치(졸업 리포트)까지 간 비율. 가장 중요한 전환 지표.",
             "가입 직후 성적표 업로드 안내·PDF 받는 법 강화"),
        item("mobile_gap", "업로드 시작률 (모바일 vs PC)", grade(mobile_start, 0.5, 0.25),
             f"모바일 {pct(mobile_start, 0)} · PC {pct(desktop_start, 0)}",
             "가입 후 성적표 업로드를 시작한 비율. 모바일에서 PDF를 찾기 어려우면 여기서 끊긴다.",
             "모바일 PDF 저장 방법 안내·PC 이어하기 링크"),
        item("upload_success_ga", "업로드 성공률 (시작→성공)", grade(upload_success, 0.85, 0.7),
             pct(upload_success, 0), "업로드를 시작한 사람 중 성공한 비율. 실패 사유는 운영 리포트의 실패 코드와 함께 본다.",
             "실패 사유별 안내 문구 개선"),
        item("retention", "1주 리텐션 (신규 코호트)", grade(m["w1_retention"], 0.15, 0.05),
             f"{pct(m['w1_retention'], 1)} (코호트 {num(m['cohort_size'])}명)",
             "2주 전 처음 온 사람이 다음 주에 다시 온 비율. 일반 웹서비스 10~20%, 저빈도 도구는 더 낮아도 정상.",
             "학기 일정(수강신청·졸업 심사) 맞춤 재방문 유도"),
        item("engagement", "참여 세션 비율", grade(m["engagement"], 0.55, 0.4),
             pct(m["engagement"], 0) + delta(m["engagement"], m["engagement_prev"], True)
             + f" · 1인당 {num((m['time_per_user'] or 0) / 60, 1) if m['time_per_user'] is not None else '—'}분",
             "10초 이상 머물렀거나 2페이지 이상 본 세션 비율. 업계 평균 약 55~60%."),
        item("adoption", "기능 채택률 (주간 사용자 대비)", NA,
             f"동글맵 {pct(ratio(m['map'], m['active']), 0)} · 동아리 {pct(ratio(m['club'], m['active']), 0)} · 게임 {pct(ratio(m['game'], m['active']), 0)}",
             "각 기능을 한 번이라도 쓴 사람 비율. 출시한 기능이 실제로 쓰이는지."),
        item("login_prompt", "비회원 로그인 유도 클릭률", grade(ratio(m["prompt_clicked"], m["prompt_shown"]), 0.1, 0.05),
             f"{pct(ratio(m['prompt_clicked'], m['prompt_shown']), 1)} (노출 {num(m['prompt_shown'])})",
             "지도·동아리에서 로그인 유도창을 본 비회원 중 로그인을 누른 비율."),
    ]


def channel_lines(ga):
    if not ga or ga.get("skipped"):
        return []
    rows = ga_summary(ga)["channels"][:5]
    return [f"{r.get('sessionDefaultChannelGroup')} {num(r.get('activeUsers'))}명" for r in rows]


# ---------------------------------------------------------------------------
# 웹 성능(실사용자 코어 웹 바이탈, GA web_vital_* 이벤트)
# ---------------------------------------------------------------------------
# 이벤트 → (라벨, 좋음 이하, 나쁨 초과 경계, 표시 함수, 설명, 손볼 때 할 일). 경계는 구글 코어 웹 바이탈 기준.
# 값은 ms, CLS 만 1000배 정수. 구글 판정처럼 p75(사용자 75%가 겪는 값 이하)로 본다.
def _sec(v):
    return f"{v / 1000:.1f}초"


def _ms(v):
    return f"{v:.0f}ms"


def _cls(v):
    return f"{v / 1000:.2f}"


VITALS = {
    "web_vital_lcp": ("LCP 가장 큰 요소 표시", 2500, 4000, _sec,
                      "화면의 가장 큰 요소(대표 제목·이미지)가 보이기까지. '다 뜬 것 같은' 시점.",
                      "글꼴 경량화·첫 화면 JS 분할·대표 이미지 즉시 로드"),
    "web_vital_inp": ("INP 입력 반응", 200, 500, _ms,
                      "누르거나 입력한 뒤 화면이 반응하기까지. 방문 중 가장 느린 반응 기준.",
                      "느린 클릭 처리(긴 작업) 쪼개기"),
    "web_vital_cls": ("CLS 화면 밀림", 100, 250, _cls,
                      "로딩 중 요소가 갑자기 밀린 정도. 누르려던 버튼이 내려가는 경험.",
                      "늦게 채워지는 목록·이미지·지도 자리 미리 확보"),
    "web_vital_ttfb": ("TTFB 첫 응답", 800, 1800, _sec,
                       "요청 후 첫 바이트가 오기까지. LCP 앞부분이자 서버·네트워크 몫.",
                       "HTML 응답 경로(Worker·Caddy) 지연 확인"),
    "web_vital_fcp": ("FCP 첫 내용 표시", 1800, 3000, _sec,
                      "화면에 무언가 처음 그려지는 시점.", None),
}
VITAL_MIN_SAMPLES = 20  # 이보다 적으면 판정하지 않는다
MOBILE = ("mobile", "tablet")
# GA 값은 측정 ID만 알면 위조할 수 있어 화면 키 형식(/clubs/:clubId 등)만 리포트에 싣는다.
PAGE_KEY = re.compile(r"^/[a-z0-9/:-]{0,60}$")


def p75(dist):
    """{값: 건수} 분포의 75번째 백분위. 비어 있으면 None."""
    total = sum(dist.values())
    if not total:
        return None
    seen = 0
    for value in sorted(dist):
        seen += dist[value]
        if seen >= 0.75 * total:
            return value
    return None


def vital_distributions(ga):
    """(이벤트, 'mobile'|'desktop', 화면) → {값: 건수}. 화면 None 은 전체 합."""
    out = {}
    for r in ((ga or {}).get("reports") or {}).get("web_vitals") or []:
        try:
            value = int(float(r.get("customEvent:metric_value")))
        except (TypeError, ValueError, OverflowError):
            continue
        device = "mobile" if r.get("deviceCategory") in MOBILE else "desktop"
        count = r.get("eventCount") or 0
        page_key = r.get("customEvent:vital_page")
        pages = [None]
        if isinstance(page_key, str) and PAGE_KEY.match(page_key):
            pages.append(page_key)
        for page in pages:
            dist = out.setdefault((r.get("eventName"), device, page), {})
            dist[value] = dist.get(value, 0) + count
    return out


def web_items(ga):
    rep = (ga or {}).get("reports") or {}
    if not ga or ga.get("skipped") or "web_vitals" not in rep:
        why = (ga or {}).get("skipped") or ((ga or {}).get("errors") or {}).get("web_vitals") or "수집 안 됨"
        return [item("web_vitals", "웹 성능 (실사용자)", NA, why[:120],
                     "GA 맞춤 측정기준 vital_page·metric_value 등록 뒤 FE 배포 이후 방문부터 채워진다.")]
    dists = vital_distributions(ga)
    items = []
    for event, (label, good, poor, fmt, meaning, action) in VITALS.items():
        mob, pc = dists.get((event, "mobile", None), {}), dists.get((event, "desktop", None), {})
        n_mob, n_pc = sum(mob.values()), sum(pc.values())
        good_mob = ratio(sum(c for v, c in mob.items() if v <= good), n_mob)
        status = grade(p75(mob), good, poor, higher_is_better=False) if n_mob >= VITAL_MIN_SAMPLES else NA
        mob_text = f"모바일 p75 {fmt(p75(mob))} · 좋음 {pct(good_mob, 0)} ({num(n_mob)}건)" if n_mob else "모바일 —"
        pc_text = f"PC p75 {fmt(p75(pc))} ({num(n_pc)}건)" if n_pc else "PC —"
        if n_mob and n_mob < VITAL_MIN_SAMPLES:
            mob_text += " 표본 부족"
        items.append(item(event, label, status, f"{mob_text} · {pc_text}",
                          f"{meaning} 좋음 {fmt(good)} 이하.", action))
    phases = lcp_phase_line(rep.get("lcp_phases"))
    if phases:
        items.append(item("lcp_phases", "LCP 구간 (모바일 평균)", NA, phases,
                          "LCP를 첫 응답·리소스 대기·다운로드·그리기 지연으로 나눈 값. 첫 응답이 크면 서버·네트워크, 나머지가 크면 화면 쪽 문제."))
    return items


def lcp_phase_line(rows_):
    totals, n = {}, 0
    for r in rows_ or []:
        if r.get("deviceCategory") not in MOBILE:
            continue
        n += r.get("eventCount") or 0
        for key in ("lcp_ttfb", "lcp_load_delay", "lcp_load_time", "lcp_render_delay"):
            totals[key] = totals.get(key, 0) + (r.get(f"customEvent:{key}") or 0)
    if not n:
        return None
    avg = {k: v / n for k, v in totals.items()}
    return (f"첫 응답 {_ms(avg.get('lcp_ttfb', 0))} · 리소스 대기 {_ms(avg.get('lcp_load_delay', 0))} · "
            f"다운로드 {_ms(avg.get('lcp_load_time', 0))} · 그리기 지연 {_ms(avg.get('lcp_render_delay', 0))} ({num(n)}건)")


def slow_pages(ga, limit=3):
    """모바일 LCP p75 가 느린 화면(표본 10건 이상)."""
    pages = []
    for (event, device, page), dist in vital_distributions(ga).items():
        if event == "web_vital_lcp" and device == "mobile" and page and sum(dist.values()) >= 10:
            pages.append({"page": page, "p75": p75(dist), "count": sum(dist.values())})
    return sorted(pages, key=lambda p: p["p75"], reverse=True)[:limit]


# ---------------------------------------------------------------------------
# 보안·배포
# ---------------------------------------------------------------------------
def security_items(gh):
    if not gh:
        return [item("security", "보안·배포", NA, "수집 안 됨", "")]
    out = []
    for repo, sec in gh.get("security", {}).items():
        dep = sec.get("dependabot")
        code = sec.get("code_scanning")
        if dep is None:
            status, value = NA, "Dependabot 조회 권한 없음(REPORT_GH_TOKEN 필요)"
        else:
            severe = dep.get("critical", 0) + dep.get("high", 0)
            status = ACT if severe else WATCH if sum(dep.values()) else OK
            value = (f"Dependabot {sum(dep.values())}건(critical {dep.get('critical', 0)}·high {dep.get('high', 0)}"
                     f", 이번 주 새 경보 {sec.get('dependabot_new', 0)})")
        if code:
            value += f" · CodeQL {sum(code.values())}건"
            if code.get("critical") or code.get("high"):
                status = ACT
            elif status in (OK, NA):
                status = WATCH
        off = [k for k, v in (sec.get("settings") or {}).items() if v == "disabled" and k in (
            "secret_scanning", "secret_scanning_push_protection", "dependabot_security_updates")]
        if off:
            value += " · 꺼짐: " + ", ".join(off)
        out.append(item(f"security_{repo}", f"{repo} 보안 경보", status, value,
                        "알려진 취약점이 있는 의존성·코드 패턴. critical·high는 이번 주 안에 패치.",
                        "Dependabot 보안 패치 PR 확인·머지"))
    runs = gh.get("runs", {})
    up = runs.get("Donggree-BE/uptime.yml")
    if up is not None:
        ok = sum(1 for r in up if r["conclusion"] == "success")
        out.append(item("uptime_runs", "외부 감시 실행", NA, f"{ok}/{len(up)}회 성공", ""))
    for key, label in (("Donggree-BE/deploy.yml", "BE 배포"), ("Donggree-FE/deploy.yml", "FE 배포"),
                       ("Donggree-BE/db-backup.yml", "DB 백업")):
        rs = runs.get(key)
        if rs is None:
            continue
        fails = sum(1 for r in rs if r["conclusion"] == "failure")
        status = ACT if fails else OK if rs else (WATCH if "백업" in label else NA)
        value = f"{len(rs)}회 중 실패 {fails}회" if rs else "실행 없음"
        out.append(item(key, label, status, value,
                        "이번 주 실행 결과." + (" 주간 백업은 매주 월 04:00에 1번 돌아야 한다." if "백업" in label else "")))
    return out


def uptime_ratio(gh):
    up = (gh or {}).get("runs", {}).get("Donggree-BE/uptime.yml")
    if not up:
        return None, 0
    return sum(1 for r in up if r["conclusion"] == "success") / len(up), len(up)


# ---------------------------------------------------------------------------
# 조립
# ---------------------------------------------------------------------------
def build(out_dir, today=None):
    ops, ga, gh = (load(os.path.join(out_dir, f)) for f in ("ops.json", "ga.json", "github.json"))
    today = today or dt.date.today()
    start = today - dt.timedelta(days=7)
    sections = {"ops": ops_items(ops), "web": web_items(ga), "product": ga_items(ga), "security": security_items(gh)}
    ratio_up, n_up = uptime_ratio(gh)
    for it in sections["ops"]:
        if it["key"] == "external_uptime" and n_up:
            it["status"] = grade(ratio_up, 0.995, 0.98)
            it["value"] = f"{pct(ratio_up, 2)} ({n_up}회 확인) · 목표 99.5%"
    priorities = [it for sec in sections.values() for it in sec if it["status"] == ACT and it.get("action")]
    priorities += [it for sec in sections.values() for it in sec if it["status"] == WATCH and it.get("action")]
    report = {
        "period": f"{start.isoformat()} ~ {(today - dt.timedelta(days=1)).isoformat()}",
        "generated_at": dt.datetime.now(dt.timezone.utc).isoformat(),
        "sections": sections,
        "priorities": [{"label": p["label"], "status": p["status"], "action": p["action"]} for p in priorities[:3]],
        "top": {k: (ops or {}).get("vectors", {}).get(k, []) for k in ("slowest_endpoints", "top_5xx", "top_4xx")},
        "channels": channel_lines(ga),
        "slow_pages": slow_pages(ga),
        "collect_errors": {name: (d or {}).get("errors") for name, d in (("ops", ops), ("ga", ga), ("github", gh))
                           if d and d.get("errors")},
        "missing": [name for name, d in (("ops", ops), ("ga", ga), ("github", gh)) if d is None],
    }
    with open(os.path.join(out_dir, "report.json"), "w", encoding="utf-8") as f:
        json.dump(report, f, ensure_ascii=False, indent=2)
    with open(os.path.join(out_dir, "report.md"), "w", encoding="utf-8") as f:
        f.write(markdown(report))
    return report


TITLES = {"ops": "🛠️ 운영 — SLO·포화도·핵심 기능", "web": "⚡ 웹 성능 — 실사용자 코어 웹 바이탈",
          "product": "📈 제품 — GA 핵심 지표", "security": "🔒 보안·배포"}


def markdown(r):
    lines = [f"# 동그리 주간 리포트 ({r['period']})", ""]
    if r["priorities"]:
        lines += ["## 이번 주 먼저 볼 것", ""] + [f"{i}. {p['status']} {p['label']} — {p['action']}"
                                               for i, p in enumerate(r["priorities"], 1)] + [""]
    for key, title in TITLES.items():
        lines += [f"## {title}", "", "| | 지표 | 값 | 의미 |", "|---|---|---|---|"]
        lines += [f"| {it['status']} | {it['label']} | {it['value']} | {it['meaning']} |" for it in r["sections"][key]]
        lines.append("")
    if r["channels"]:
        lines += ["유입 채널: " + " · ".join(r["channels"]), ""]
    if r.get("slow_pages"):
        lines += ["LCP 느린 화면 (모바일 p75): " + " · ".join(
            f"{p['page']} {_sec(p['p75'])} ({p['count']}건)" for p in r["slow_pages"]), ""]
    top = r["top"]
    if top.get("slowest_endpoints"):
        lines += ["느린 API (p95): " + " · ".join(
            f"{e.get('method')} {e.get('uri')} {e['value'] * 1000:.0f}ms" for e in top["slowest_endpoints"]), ""]
    if top.get("top_5xx"):
        lines += ["5xx 많은 API: " + " · ".join(
            f"{e.get('method')} {e.get('uri')} {e.get('status')} {e['value']:.0f}건" for e in top["top_5xx"]), ""]
    if r["missing"] or r["collect_errors"]:
        lines += ["수집 실패: " + ", ".join(r["missing"] + list(r["collect_errors"])), ""]
    return "\n".join(lines)


def discord_payload(r, run_url=None):
    embeds = []
    colors = {"ops": 0x22C55E, "web": 0xA855F7, "product": 0x3B82F6, "security": 0xF59E0B}
    # Discord의 한 메시지당 임베드 합계 제한을 네 섹션에 나눠 적용한다.
    section_limit = 6000 // len(TITLES)
    for key, title in TITLES.items():
        body = "\n".join(f"{it['status']} **{it['label']}** {it['value']}" for it in r["sections"][key])
        if key == "web" and r.get("slow_pages"):
            body += "\n느린 화면: " + " · ".join(f"{p['page']} {_sec(p['p75'])}" for p in r["slow_pages"])
        if key == "product" and r["channels"]:
            body += "\n유입: " + " · ".join(r["channels"])
        limit = section_limit - len(title)
        if len(body) > limit:
            body = body[:limit - 1] + "…"
        embeds.append({"title": title, "description": body, "color": colors[key]})
    head = f"📊 **동그리 주간 리포트** {r['period']}"
    if r["priorities"]:
        head += "\n**먼저 볼 것:** " + " / ".join(f"{p['status']} {p['label']}" for p in r["priorities"])
    if r["missing"] or r["collect_errors"]:
        head += "\n수집 실패: " + ", ".join(r["missing"] + list(r["collect_errors"]))
    if run_url:
        head += f"\n상세(report.md·json): {run_url}"
    return {"content": head[:1900], "embeds": embeds, "allowed_mentions": {"parse": []}}


def post_weekly(payload):
    webhook = os.environ.get("DISCORD_WEEKLY_WEBHOOK_URL", "").strip()
    if not webhook:
        raise SystemExit("DISCORD_WEEKLY_WEBHOOK_URL 미설정")
    try:
        # wait=true로 메시지 저장을 확인한다. 응답 원문과 웹훅 URL은 로그에 남기지 않는다.
        url = urllib.parse.urlsplit(webhook)
        if url.scheme != "https" or url.netloc not in ("discord.com", "discordapp.com") or not re.fullmatch(
            r"/api/(?:v\d+/)?webhooks/\d+/[\w.-]+/?", url.path
        ):
            raise SystemExit("주간 디스코드 웹훅 URL 형식 확인 필요")
        query = dict(urllib.parse.parse_qsl(url.query))
        query["wait"] = "true"
        req = urllib.request.Request(
            url._replace(query=urllib.parse.urlencode(query), fragment="").geturl(),
            data=json.dumps(payload).encode(),
            headers={
                "Content-Type": "application/json",
                "User-Agent": "DiscordBot (https://github.com/DonggukDegree/Donggree-BE, 1.0)",
            },
        )
        with urllib.request.urlopen(req, timeout=30) as res:
            if res.status != 200 or not json.load(res).get("id"):
                raise SystemExit("주간 디스코드 메시지 생성 미확인")
    except urllib.error.HTTPError as exc:
        # 오류 메시지에 요청 정보가 포함될 수 있어 숫자 코드만 표시한다.
        detail = ""
        try:
            code = json.loads(exc.read(4096)).get("code")
            if isinstance(code, int):
                detail = f" (Discord 코드 {code})"
        except (ValueError, AttributeError, OSError):
            pass
        raise SystemExit(f"주간 디스코드 전송 실패 HTTP {exc.code}{detail}") from None
    except (OSError, ValueError, AttributeError, http.client.HTTPException):
        raise SystemExit("주간 디스코드 연결 또는 응답 확인 실패") from None
    print("주간 디스코드 메시지 생성 확인 (HTTP 200)")


def main():
    parser = argparse.ArgumentParser(description="동그리 주간 리포트 생성 및 전송")
    parser.add_argument("out", nargs="?", default="out")
    mode = parser.add_mutually_exclusive_group()
    mode.add_argument("--post", action="store_true", help="생성 후 전송")
    mode.add_argument("--post-only", action="store_true", help="저장한 report.json 전송")
    mode.add_argument("--test-webhook", action="store_true", help="실제 지표 없이 테스트 메시지만 전송")
    args = parser.parse_args()
    if args.test_webhook:
        post_weekly({
            "content": "🧪 [동그리 BE · 주간 리포트 테스트]",
            "embeds": [{"title": "리포트 연결 확인", "description": "주간 전용 웹훅의 메시지와 임베드 전송 테스트입니다."}],
            "allowed_mentions": {"parse": []},
        })
        return
    if args.post_only:
        report = load(os.path.join(args.out, "report.json"))
        if not report:
            raise SystemExit("전송할 report.json 확인 필요")
    else:
        report = build(args.out)
        print(markdown(report))
    if args.post or args.post_only:
        post_weekly(discord_payload(report, os.environ.get("RUN_URL")))


if __name__ == "__main__":
    main()
