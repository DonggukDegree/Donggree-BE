# 성적표 제출 5xx 추적

Caddy 2.10.2에서 확인한 [설정 조각](pdf-upload-observability.caddyfile)을 운영 담당자가 동그리 사이트에 적용한다. 사이트 바깥에 파일을 import한 뒤, 사이트 블록에 `import pdf_upload_observability /path/to/pdf-upload-access.json`을 추가한다. 기존 `handle_errors` 안에서 오류 페이지 응답 전에 `import pdf_upload_gateway_error`를 추가한다. 오류 핸들러가 없다면 아래처럼 Caddy가 반환하던 HTTP 상태를 유지한다.

```caddyfile
handle_errors {
    import pdf_upload_gateway_error
    respond "" {err.status_code}
}
```

운영 설정과 로그 디렉터리 권한을 확인한 뒤 운영 담당자가 `caddy validate`를 실행한다. Caddy는 이 경로에 제출 ID를 그대로 전달한다. 앱의 다른 API·프록시 대상·인증·재시도 설정은 기존 사이트 블록에서 관리한다. PDF 전용 접근 로그는 응답 상태·시각·지연과 검증된 참조만 보관한다. 기존 공용 Loki 수집 대상은 운영 환경에서 별도로 확인한다.

| 확인 순서 | 해석 |
| --- | --- |
| Caddy 로그에서 `upload_attempt_id` 또는 `cloudflare_ray_id` 검색 | `gateway_reason`이 있으면 Caddy가 오류 응답을 만들었다. 타임아웃·연결 불가·DNS·연결 종료·TLS·기타를 구분한다. |
| Spring 로그에서 같은 `upload_attempt_id` 또는 Caddy의 `backend_request_id` 검색 | `pdf_upload_received`는 요청 도착, `pdf_upload_committed`는 DB 커밋, `pdf_upload_completed`는 Spring 응답 2xx, `request_failure`는 실패다. `stage`, `root_exception_type`, 필요한 경우 `sql_state`를 확인한다. |
| Caddy 오류가 있고 Spring의 응답 완료가 없음 | 앱에 도착했는지, DB 커밋까지 마쳤는지 확인한다. 커밋 기록을 찾으면 응답 전송 실패와 저장 실패를 구분할 수 있다. 도착만 기록됐으면 같은 시각의 애플리케이션 재시작이나 시간 초과를 대조한다. |
| Caddy와 Spring 모두 기록 없음 | 시간대와 Ray ID를 기준으로 Cloudflare의 Edge/Origin 응답 상태를 확인한다. 건별 조회 가능 여부는 Cloudflare 플랜과 로그 보관에 따라 달라진다. |

Spring `pdf_upload_persist`에는 트랜잭션 커밋까지 포함된다. 명시적으로 분류된 기존 오류 단계(예: `pdf_json_encode`)도 유지된다. 참조는 진단용이며 인증·사용자 식별·중복 저장 방지에 쓰지 않는다.

```logql
{service_name="donggree-backend"} | json | upload_attempt_id="<제출 UUID>"
```

[Cloudflare의 5xx 및 Ray ID 조회 안내](https://developers.cloudflare.com/support/troubleshooting/http-status-codes/cloudflare-5xx-errors/)
