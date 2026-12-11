"""주간 리포트: 홈서버 Prometheus 에서 지난 7일 운영 지표를 모은다.

홈서버 러너에서 Prometheus 컨테이너의 네트워크를 공유해 실행한다(외부에 포트를 열지 않음).
    docker run --rm --network container:prometheus -v "$PWD:/w" -w /w python:3.12-alpine \
      python scripts/weekly-report/collect_prometheus.py out/ops.json

로컬(노트북)에서는 /grafana 터널을 열고 Grafana Viewer 토큰으로 같은 조회를 할 수 있다.
    PROM_URL=http://localhost:13000/api/datasources/proxy/uid/prometheus \
    PROM_TOKEN_FILE=~/.config/donggree/grafana-token python3 scripts/weekly-report/collect_prometheus.py out/ops.json

표준 라이브러리만 쓴다. 조회 하나가 실패해도 나머지는 계속 모으고, 실패한 항목은 errors 에 남긴다.
"""

import json
import os
import sys
import urllib.parse
import urllib.request

PROM = os.environ.get("PROM_URL", "http://localhost:9090")

J = 'job="donggree-backend"'
ALL = 'uri!~"/(actuator|api/admin|admin)(/.*)?"'
HEAVY = "/api/users/me/reports.*|/api/admin/reports/preview.*|/api/clubs/images.*"
GEN = f'uri!~"/(actuator|api/admin|admin)(/.*)?|{HEAVY}"'
HV = f'uri=~"{HEAVY}"'
C = "http_server_requests_seconds_count"
B = "http_server_requests_seconds_bucket"
DB = 'application="donggree",datname="donggree"'


def total(w, off=""):
    return f"sum(increase({C}{{{J},{ALL}}}[{w}]{off}))"


def errors5(w, off=""):
    return f'(sum(increase({C}{{{J},status=~"5..",{ALL}}}[{w}]{off})) or vector(0))'


def op(name, outcome, w="7d"):
    return (
        f'(sum(increase(donggree_operation_seconds_count{{{J},operation="{name}",'
        f'outcome="{outcome}",actor!="admin"}}[{w}])) or vector(0))'
    )


# 값 하나(스칼라)로 끝나는 조회. 지난주 비교가 필요한 것은 offset 7d 로 한 번 더 조회한다.
SCALARS = {
    # 트래픽
    "requests": total("7d"),
    "requests_prev": total("7d", " offset 7d"),
    "tps_avg": f"{total('7d')} / 604800",
    "tps_peak": f"max_over_time(sum(rate({C}{{{J},{ALL}}}[5m]))[7d:5m])",
    # 가용성 SLI (목표 99.5%)
    "availability": f"1 - {errors5('7d')} / {total('7d')}",
    "availability_prev": f"1 - {errors5('7d', ' offset 7d')} / {total('7d', ' offset 7d')}",
    "errors_5xx": errors5("7d"),
    "error_budget_30d": f"1 - ({errors5('30d')} / {total('30d')}) / 0.005",
    "client_errors_4xx": (
        f'(sum(increase({C}{{{J},status=~"4..",{ALL}}}[7d])) or vector(0))'
        f' - (sum(increase({C}{{{J},uri="/api/users/me",status="401"}}[7d])) or vector(0))'
    ),
    # 응답 속도 SLI (일반 API 300ms 이내 95%, 무거운 API 5초 이내 99%)
    "latency_300ms": (
        f'sum(increase({B}{{{J},{GEN},le="0.3"}}[7d])) / sum(increase({C}{{{J},{GEN}}}[7d]))'
    ),
    "latency_300ms_prev": (
        f'sum(increase({B}{{{J},{GEN},le="0.3"}}[7d] offset 7d))'
        f" / sum(increase({C}{{{J},{GEN}}}[7d] offset 7d))"
    ),
    "heavy_5s": f'sum(increase({B}{{{J},{HV},le="5.0"}}[7d])) / sum(increase({C}{{{J},{HV}}}[7d]))',
    "p95_general": f"histogram_quantile(0.95, sum by (le) (increase({B}{{{J},{GEN}}}[7d])))",
    "p99_general": f"histogram_quantile(0.99, sum by (le) (increase({B}{{{J},{GEN}}}[7d])))",
    # 포화도
    "pool_util_max": (
        f"max_over_time((max(hikaricp_connections_active{{{J}}} / hikaricp_connections_max{{{J}}}))[7d:5m])"
    ),
    "pool_util_avg": (
        f"avg_over_time((max(hikaricp_connections_active{{{J}}} / hikaricp_connections_max{{{J}}}))[7d:5m])"
    ),
    "pool_pending_max": f"max_over_time(max(hikaricp_connections_pending{{{J}}})[7d:5m])",
    "pool_timeouts": f"sum(increase(hikaricp_connections_timeout_total{{{J}}}[7d])) or vector(0)",
    "db_cache_hit": (
        f"sum(increase(pg_stat_database_blks_hit{{{DB}}}[7d])) / "
        f"(sum(increase(pg_stat_database_blks_hit{{{DB}}}[7d])) + sum(increase(pg_stat_database_blks_read{{{DB}}}[7d])))"
    ),
    "db_conn_util_max": (
        'max_over_time((sum(pg_stat_database_numbackends{application="donggree"}) '
        '/ max(pg_settings_max_connections{application="donggree"}))[7d:5m])'
    ),
    "db_query_mean_ms_max": 'max_over_time(max(pg_stat_statements_mean_time_ms{application="donggree"})[7d:5m])',
    "heap_live_max": (
        f"max_over_time(max(jvm_gc_live_data_size_bytes{{{J}}} / jvm_gc_max_data_size_bytes{{{J}}})[7d:5m])"
    ),
    "cpu_max": f"max_over_time(max(process_cpu_usage{{{J}}})[7d:5m])",
    "disk_free_min": f"min_over_time(min(disk_free_bytes{{{J}}} / disk_total_bytes{{{J}}})[7d:5m])",
    "restarts": f"changes(process_start_time_seconds{{{J}}}[7d])",
    "up_ratio": f"avg_over_time(up{{{J}}}[7d])",
    "error_logs": f'sum(increase(logback_events_total{{{J},level="error"}}[7d])) or vector(0)',
    # 핵심 기능 (서버 처리 횟수, 관리자 제외)
    "login_success": op("login", "success"),
    "login_failure": op("login", "failure"),
    "upload_success": op("pdf_upload", "success"),
    "upload_failure": op("pdf_upload", "failure"),
    "report_success": op("report_summary", "success"),
    "report_failure": op("report_summary", "failure"),
    "mail_sent": f'sum(increase(donggree_mail_events_total{{{J},action="sent"}}[7d])) or vector(0)',
    "mail_failed": f'sum(increase(donggree_mail_events_total{{{J},action="failed"}}[7d])) or vector(0)',
    # 데이터 범위: 30일 SLO 가 실제로 며칠치로 계산됐는지 알려 준다.
    "data_days": f"(time() - min_over_time(timestamp(up{{{J}}})[30d:1h])) / 86400",
}

# 여러 줄(라벨별)로 나오는 조회.
VECTORS = {
    "slowest_endpoints": (
        f"topk(5, histogram_quantile(0.95, sum by (le, method, uri) (increase({B}{{{J},{ALL}}}[7d])))"
        f" and on (method, uri) sum by (method, uri) (increase({C}{{{J},{ALL}}}[7d])) >= 20)"
    ),
    "top_5xx": f'topk(5, sum by (method, uri, status) (increase({C}{{{J},status=~"5..",{ALL}}}[7d])) > 0)',
    "top_4xx": (
        f'topk(5, sum by (method, uri, status) (increase({C}{{{J},status=~"4..",{ALL}}}[7d])) > 0)'
    ),
    "top_requests": f"topk(5, sum by (method, uri) (increase({C}{{{J},{ALL}}}[7d])))",
}


def query(expr):
    url = f"{PROM}/api/v1/query?" + urllib.parse.urlencode({"query": expr})
    req = urllib.request.Request(url)
    # 로컬에서 Grafana 프록시로 조회할 때만 쓴다(PROM_URL=.../api/datasources/proxy/uid/prometheus, Viewer 토큰 파일).
    token_file = os.environ.get("PROM_TOKEN_FILE")
    if token_file:
        with open(os.path.expanduser(token_file), encoding="utf-8") as f:
            req.add_header("Authorization", f"Bearer {f.read().strip()}")
    with urllib.request.urlopen(req, timeout=60) as res:
        body = json.load(res)
    if body.get("status") != "success":
        raise RuntimeError(body.get("error", "unknown error"))
    return body["data"]["result"]


def to_float(sample):
    v = float(sample["value"][1])
    return None if v != v or v in (float("inf"), float("-inf")) else v  # NaN·Inf 는 값 없음


def main(out_path):
    result = {"scalars": {}, "vectors": {}, "errors": {}}
    for key, expr in SCALARS.items():
        try:
            rows = query(expr)
            result["scalars"][key] = to_float(rows[0]) if rows else None
        except Exception as e:  # noqa: BLE001 — 항목 하나 실패로 리포트 전체를 버리지 않는다
            result["errors"][key] = str(e)[:200]
    for key, expr in VECTORS.items():
        try:
            result["vectors"][key] = [
                {**row["metric"], "value": to_float(row)} for row in query(expr) if to_float(row) is not None
            ]
        except Exception as e:  # noqa: BLE001
            result["errors"][key] = str(e)[:200]
    os.makedirs(os.path.dirname(out_path) or ".", exist_ok=True)
    with open(out_path, "w", encoding="utf-8") as f:
        json.dump(result, f, ensure_ascii=False, indent=2)
    print(f"Prometheus: 값 {len(result['scalars'])}개, 실패 {len(result['errors'])}개")


if __name__ == "__main__":
    main(sys.argv[1] if len(sys.argv) > 1 else "out/ops.json")
