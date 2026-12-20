# 동그리 5xx 운영 추적

Spring은 HTTP 5xx를 처리 단계·예외 유형·서버 요청 ID와 함께 기록한다. 성적표 제출은 브라우저가 만든 제출 ID로 연결하고, 도착·DB 커밋·응답 완료를 구분한다. 사용자 화면에는 기존 재시도 안내를 표시한다.

## 맥미니 적용

1. Caddy의 `sites/`에 [설정 조각](pdf-upload-observability.caddyfile)을 `donggree-observability.inc`로 둔다. `sites/donggree.caddy`에서 사이트 블록 앞에 `import /etc/caddy/sites/donggree-observability.inc`를 추가한다.
2. `http://donggree.site` 블록에 `import donggree_api_observability /data/donggree-monitoring/api-access.jsonl`을 추가한다. 기존 `handle_errors`가 있으면 그 안에서 응답보다 앞에 `import donggree_gateway_error`를 추가한다. 없다면 아래 블록을 동그리 사이트에만 추가한다.
3. Caddy의 호스트 `data/donggree-monitoring` 경로를 만들고 Caddy 쓰기 및 수집기 읽기 권한을 확인한다. `docker exec caddy caddy validate --config /etc/caddy/Caddyfile --adapter caddyfile`로 검사한다. 공용 Caddy의 리로드는 기존 WebSocket 연결에 영향이 있을 수 있으므로 운영 담당자가 적용 시간을 조율한다.
4. `DONGGREE_CADDY_LOG_DIR`에 위 호스트 디렉터리, `DONGGREE_LOG_NETWORK`에 Loki에 연결된 Docker 네트워크, `DONGGREE_LOKI_PUSH_URL`에 기존 Loki의 `/loki/api/v1/push` URL을 설정한다. 이 디렉터리에서 `docker compose -p donggree-caddy-observability up -d`로 전용 수집기만 실행한다. 수집기는 포트를 공개하지 않으며 동그리 디렉터리만 읽는다.
5. 생성된 Grafana 파일의 `DonggreeImmediateFailures` 그룹만 기존 동그리 폴더에 등록한다. 두 규칙은 기존 `donggree-discord`를 사용한다. 운영 Grafana의 공용 정책 및 다른 팀의 규칙은 현재 설정을 유지한다.

```caddyfile
handle_errors 5xx {
    import donggree_gateway_error
    respond "" {err.status_code}
}
```

## 디스코드 수신과 로그 조회

Grafana는 30초마다 최근 2분의 로그를 검사한다. 5xx 한 건부터 감지하고, 같은 조건에서 연달아 나온 오류는 묶어서 알린다. Spring이 보낸 500을 Caddy가 그대로 전달한 경우에는 Spring 규칙에서만 감지된다.

| 알림 | 조회 기준 |
| --- | --- |
| 동그리 API 서버 오류 | `{service_name="donggree-backend"} \| json`에서 알림의 `endpoint`, `http_status`, `stage`와 시각을 기준으로 조회 |
| 동그리 Caddy 게이트웨이 오류 | `{service_name="donggree-caddy"} \| json`에서 알림의 `operation`, `status`, `gateway_reason`으로 조회 |

성적표 오류는 `upload_attempt_id`로 두 로그를 연결한다. Caddy 로그의 `backend_request_id`는 Spring의 `request_id`와 같다. `pdf_upload_committed`가 있으면 응답이 끊겨도 DB 커밋을 확인할 수 있다. 요청·응답 원문, PDF 내용, 인증 정보는 전용 로그에서 제외한다.

두 로그에 기록이 없는 Cloudflare 자체 오류는 Cloudflare에서 발생 시각과 5xx 집계를 확인한다. 개별 요청 조회는 계정의 Cloudflare 로그 기능과 보관 범위에 따른다. [Cloudflare 5xx 조회](https://developers.cloudflare.com/support/troubleshooting/http-status-codes/cloudflare-5xx-errors/)

재현 점검은 별도 테스트 경로와 프로세스에서 수행한다. 정상 연결된 테스트 서버가 반환한 500과, 업스트림 연결을 거부한 Caddy의 502가 각각 해당 규칙에서만 감지되는지 확인한다.
