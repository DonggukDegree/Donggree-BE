#!/usr/bin/env bash
# 로컬 회귀 검사. 외부 네트워크와 호스트 포트를 쓰지 않고 임시 DB에서만 실행한다.
set -euo pipefail
cd "$(dirname "$0")"

cleanup() {
  if [[ -n "${exporter:-}" ]]; then docker rm -f "$exporter" >/dev/null; fi
  if [[ -n "${db:-}" ]]; then docker rm -f "$db" >/dev/null; fi
}
db=
exporter=
trap cleanup EXIT

db=$(docker run -d --rm --network none --tmpfs /var/lib/postgresql/data \
  -e POSTGRES_HOST_AUTH_METHOD=trust -e POSTGRES_DB=donggree \
  postgres:16 -c shared_preload_libraries=pg_stat_statements)
for i in {1..30}; do
  if docker exec "$db" pg_isready -h 127.0.0.1 -U postgres -d donggree >/dev/null; then break; fi
  sleep 1
done

# 같은 쿼리를 두 사용자가 세 번 실행한다. 별도 DB의 네 번째 호출은 제외해야 한다.
docker exec -i "$db" psql -Xq -v ON_ERROR_STOP=1 -U postgres -d donggree <<'SQL'
\o /dev/null
CREATE EXTENSION pg_stat_statements;
CREATE ROLE second_user;
SELECT pg_sleep(0.04), 736;
SET ROLE second_user;
SELECT pg_sleep(0.02), 736;
SELECT pg_sleep(0.02), 736;
RESET ROLE;
CREATE TABLE sample_service (id integer);
SELECT id FROM public.sample_service;
SELECT id FROM public.sample_service;
SELECT count(*) FROM pg_stat_activity;
-- 같은 모양의 쿼리를 다른 테이블로 실행해 전체 순위 밖에도 서비스 행이 남는지 확인한다.
SELECT format('CREATE TABLE fixture_%s (id integer)', n) FROM generate_series(1, 12) n \gexec
SELECT format('SELECT pg_sleep(0.003) FROM fixture_%s RIGHT JOIN pg_database ON false LIMIT 1', n)
FROM generate_series(1, 12) n \gexec
\c postgres
SELECT pg_sleep(0.06), 736;
SQL

for version in v0.15.0 v0.16.0; do
  exporter=$(docker run -d --rm --network "container:$db" \
    -e 'DATA_SOURCE_NAME=postgresql://postgres@127.0.0.1:5432/donggree?sslmode=disable' \
    -e PG_EXPORTER_EXTEND_QUERY_PATH=/tmp/queries.yaml \
    -v "$PWD/queries.yaml:/tmp/queries.yaml:ro" \
    "quay.io/prometheuscommunity/postgres-exporter:$version")
  for i in {1..30}; do
    if docker exec "$exporter" wget -qO- http://127.0.0.1:9187/ >/dev/null; then break; fi
    sleep 1
  done

  docker exec "$exporter" wget -qO- http://127.0.0.1:9187/metrics | awk '
    /^pg_up / { up = $NF }
    /^pg_exporter_last_scrape_error / { ok = ($NF == 0) }
    /^pg_stat_statements_mean_time_ms\{/ { summary++ }
    /^pg_stat_statements_top_calls\{.*pg_sleep.*workload="unknown"/ { calls++; total = $NF }
    /^pg_stat_statements_top_mean_ms\{.*pg_sleep.*workload="unknown"/ { means++ }
    /^pg_stat_statements_top_max_ms\{.*pg_sleep.*workload="unknown"/ { maxima++ }
    /^pg_stat_statements_top_calls\{.*workload="service"/ { service++; service_calls = $NF }
    /^pg_stat_statements_top_calls\{.*workload="monitoring"/ { monitoring++ }
    END {
      if (service != 1 || service_calls != 2 || monitoring != 10) {
        print "분류별 상위 쿼리 검증 실패" > "/dev/stderr"
        exit 1
      }
      if (up != 1 || !ok || summary != 1 || calls != 1 || total != 3 || means != 1 || maxima != 1) {
        print "기본 지표 또는 쿼리별 집계 검증 실패" > "/dev/stderr"
        exit 1
      }
    }'
  echo "$version 수집 및 중복 방지 확인"
  docker rm -f "$exporter" >/dev/null
  exporter=
done
