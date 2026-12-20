"""rules.yml(Prometheus 규칙 문법)을 Grafana 알림 프로비저닝 파일로 변환한다.

    python3 monitoring/alerting/generate_grafana.py          # 생성
    python3 monitoring/alerting/generate_grafana.py --check  # 생성 결과가 커밋된 파일과 같은지 검사(CI)

왜 Grafana 알림인가
    홈서버 Prometheus·Alertmanager 는 여러 서비스가 함께 쓰고 설정 원본이 다른 팀 레포에 있다.
    Grafana 알림은 규칙마다 연락 지점을 직접 지정할 수 있어(notification_settings) 공용 경로를 건드리지 않고
    동그리 경보만 동그리 디스코드로 보낼 수 있다.

변환 규칙
    - 규칙 하나 = Grafana 규칙 하나. 쿼리 A(PromQL/LogQL, instant) + 조건 C(A 가 반환한 시계열은 모두 발생).
      rules.yml 의 expr 가 임계 판정까지 하므로, 남은 시계열이 곧 발생이다(값은 0 이상).
    - 결과가 비면 정상(noDataState: OK), 판정 오류도 정상(execErrState: OK). 판정 오류는
      DonggreeRuleEvaluationFailing 이 알리고, Prometheus·Grafana 자체 장애는 Watchdog 침묵으로 바깥에서 안다.
    - 어노테이션의 {{ $value }} 는 Grafana 문법 {{ with $values.A }}{{ .Value }}{{ end }} 로 바꾼다.
    - Watchdog 은 healthchecks 연락 지점으로 1분마다, 나머지는 디스코드로 보낸다(critical 1시간·warning 6시간 재알림).
    - 비밀값(웹훅·핑 주소)은 Grafana 컨테이너 환경변수로 주입한다. 이 파일에는 변수 이름만 들어간다.
"""

import pathlib
import re
import sys

import yaml

HERE = pathlib.Path(__file__).resolve().parent
RULES = HERE / "rules.yml"
LOG_RULES = HERE / "log-rules.yml"
TEMPLATE = HERE / "discord.tmpl"
OUTPUT = HERE.parent / "grafana" / "provisioning" / "alerting" / "donggree-alerting.yaml"

FOLDER = "Donggree"
DATASOURCE_UID = "prometheus"
DISCORD = "donggree-discord"
WATCHDOG = "donggree-watchdog"
REPEAT = {"critical": "1h", "warning": "6h"}

HEADER = """\
# 자동 생성 파일 — 직접 고치지 말 것.
# 원본: monitoring/alerting/rules.yml·log-rules.yml(규칙)·discord.tmpl(메시지). 생성: python3 monitoring/alerting/generate_grafana.py
#
# Grafana 가 시작할 때 읽는다(로컬 compose·홈서버 공용 Grafana 공통). 필요한 Grafana 환경변수:
#   DONGGREE_DISCORD_ALERT_WEBHOOK  동그리 경보 디스코드 웹훅
#   DONGGREE_WATCHDOG_PING_URL      healthchecks.io 핑 주소(맥미니 다운 감지)
"""


def rule_uid(name):
    base = re.sub(r"^Donggree", "", name)
    kebab = re.sub(r"(?<!^)(?=[A-Z])", "-", base).lower()
    return f"donggree-{kebab}"[:40]


def to_grafana_annotation(text):
    # Prometheus 템플릿의 {{ $value ... }} 를 Grafana 의 쿼리 A 값으로 바꾼다.
    # 결과가 비면(정상 상태) $values.A 가 없어 humanizePercentage 등이 실패하므로 값이 있을 때만 출력한다.
    return re.sub(r"\{\{\s*\$value\b(.*?)\}\}", r"{{ with $values.A }}{{ .Value\1}}{{ end }}", text)


def to_grafana_rule(rule, datasource_uid=DATASOURCE_UID):
    name = rule["alert"]
    severity = rule["labels"]["severity"]
    labels = {"service": "donggree", **rule["labels"]}
    annotations = {k: to_grafana_annotation(v) for k, v in rule.get("annotations", {}).items()}
    if name == "Watchdog":
        notification = {
            "receiver": WATCHDOG,
            "group_by": ["alertname", "grafana_folder"],
            "group_wait": "0s",
            "group_interval": "1m",
            "repeat_interval": "1m",
        }
    else:
        notification = {
            "receiver": DISCORD,
            "group_by": ["alertname", "grafana_folder"],
            "group_wait": "0s" if datasource_uid == "loki" else "30s",
            "group_interval": "5m",
            "repeat_interval": REPEAT[severity],
        }
    if datasource_uid == "loki":
        model = {"refId": "A", "expr": " ".join(rule["expr"].split()), "queryType": "instant", "editorMode": "code"}
    else:
        model = {
            "refId": "A",
            "expr": " ".join(rule["expr"].split()),
            "instant": True,
            "range": False,
            "intervalMs": 1000,
            "maxDataPoints": 43200,
        }
    return {
        "uid": rule_uid(name),
        "title": name,
        "condition": "C",
        "data": [
            {
                "refId": "A",
                "relativeTimeRange": {"from": 3600, "to": 0},
                "datasourceUid": datasource_uid,
                "model": model,
            },
            {
                "refId": "C",
                "datasourceUid": "__expr__",
                "model": {
                    "refId": "C",
                    "type": "threshold",
                    "expression": "A",
                    # expr 가 이미 걸러낸 시계열(값 0 이상)은 모두 발생으로 본다.
                    "conditions": [{"evaluator": {"type": "gt", "params": [-1]}}],
                },
            },
        ],
        "noDataState": "OK",
        "execErrState": "OK",
        "for": rule.get("for", "0s"),
        "labels": labels,
        "annotations": annotations,
        "isPaused": False,
        "notification_settings": notification,
    }


class _Dumper(yaml.SafeDumper):
    """여러 줄 문자열(메시지 템플릿)을 블록(|) 형식으로 내보내 사람이 읽을 수 있게 한다."""


def _str(dumper, value):
    if "\n" in value:
        return dumper.represent_scalar("tag:yaml.org,2002:str", value, style="|")
    return dumper.represent_scalar("tag:yaml.org,2002:str", value)


_Dumper.add_representer(str, _str)


def build():
    source = yaml.safe_load(RULES.read_text(encoding="utf-8"))
    groups = []
    log_source = yaml.safe_load(LOG_RULES.read_text(encoding="utf-8"))
    for datasource_uid, config in ((DATASOURCE_UID, source), ("loki", log_source)):
        for group in config["groups"]:
            groups.append({
                "orgId": 1,
                "name": group["name"],
                "folder": FOLDER,
                "interval": group.get("interval", "1m"),
                "rules": [to_grafana_rule(r, datasource_uid) for r in group["rules"]],
            })
    doc = {
        "apiVersion": 1,
        "contactPoints": [
            {
                "orgId": 1,
                "name": DISCORD,
                "receivers": [{
                    "uid": DISCORD,
                    "type": "discord",
                    "settings": {
                        "url": "${DONGGREE_DISCORD_ALERT_WEBHOOK}",
                        "title": '{{ template "donggree.discord.title" . }}',
                        "message": '{{ template "donggree.discord.message" . }}',
                        # 디스코드 웹훅에 설정한 이름·아이콘으로 보낸다(False면 'Grafana'로 표시).
                        "use_discord_username": True,
                    },
                    "disableResolveMessage": False,
                }],
            },
            {
                "orgId": 1,
                "name": WATCHDOG,
                "receivers": [{
                    "uid": WATCHDOG,
                    "type": "webhook",
                    "settings": {"url": "${DONGGREE_WATCHDOG_PING_URL}", "httpMethod": "POST"},
                    # 해결 알림도 핑으로 기록되므로 보내지 않는다(Watchdog 이 멈추면 핑이 끊겨야 한다).
                    "disableResolveMessage": True,
                }],
            },
        ],
        "templates": [{"orgId": 1, "name": "donggree-discord", "template": TEMPLATE.read_text(encoding="utf-8")}],
        "groups": groups,
    }
    body = yaml.dump(doc, Dumper=_Dumper, allow_unicode=True, sort_keys=False, width=100000, default_flow_style=False)
    return HEADER + body


def main():
    output = build()
    if "--check" in sys.argv:
        current = OUTPUT.read_text(encoding="utf-8") if OUTPUT.exists() else ""
        if current != output:
            print(f"{OUTPUT.relative_to(HERE.parent.parent)} 가 rules.yml·discord.tmpl 과 다릅니다. "
                  "python3 monitoring/alerting/generate_grafana.py 로 다시 생성하세요.", file=sys.stderr)
            sys.exit(1)
        print("Grafana 알림 프로비저닝 파일 최신 상태")
        return
    OUTPUT.parent.mkdir(parents=True, exist_ok=True)
    OUTPUT.write_text(output, encoding="utf-8")
    print(f"생성: {OUTPUT}")


if __name__ == "__main__":
    main()
