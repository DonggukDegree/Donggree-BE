"""주간 리포트: GitHub 에서 보안 경보 수, 외부 감시(uptime) 결과, 배포·백업 실행 결과를 모은다.

GH_TOKEN 으로 조회한다. 기본 GITHUB_TOKEN 은 이 레포만 볼 수 있어 FE 레포·Dependabot 경보는
REPORT_GH_TOKEN(fine-grained, 두 레포 Dependabot alerts·Code scanning alerts·Actions 읽기)이 있어야 나온다.
권한이 없으면 해당 항목만 errors 에 남긴다.
"""

import datetime as dt
import json
import os
import sys
import urllib.parse
import urllib.request

API = "https://api.github.com"
OWNER = "DonggukDegree"
REPOS = ["Donggree-FE", "Donggree-BE"]


def get(path, params=None):
    url = f"{API}{path}" + ("?" + urllib.parse.urlencode(params) if params else "")
    req = urllib.request.Request(
        url,
        headers={
            "Authorization": f"Bearer {os.environ['GH_TOKEN']}",
            "Accept": "application/vnd.github+json",
            "X-GitHub-Api-Version": "2022-11-28",
        },
    )
    with urllib.request.urlopen(req, timeout=30) as res:
        return json.load(res)


def paged(path, params):
    out, page = [], 1
    while page <= 10:
        batch = get(path, {**params, "per_page": 100, "page": page})
        items = batch.get("workflow_runs", batch) if isinstance(batch, dict) else batch
        out.extend(items)
        if len(items) < 100:
            break
        page += 1
    return out


def severity_counts(alerts, key):
    counts = {}
    for a in alerts:
        sev = key(a) or "unknown"
        counts[sev] = counts.get(sev, 0) + 1
    return counts


def runs(repo, workflow, since):
    items = paged(
        f"/repos/{OWNER}/{repo}/actions/workflows/{workflow}/runs",
        {"created": f">={since}", "status": "completed"},
    )
    return [{"conclusion": r["conclusion"], "created_at": r["created_at"], "url": r["html_url"]} for r in items]


def main(out_path):
    since = (dt.datetime.now(dt.timezone.utc) - dt.timedelta(days=7)).date().isoformat()
    result = {"since": since, "security": {}, "runs": {}, "errors": {}}
    for repo in REPOS:
        sec = {}
        try:
            # Dependabot 경보 API 는 page 대신 커서 방식이라 한 번에 최대 100건만 본다(그 이상이면 "100+").
            alerts = get(f"/repos/{OWNER}/{repo}/dependabot/alerts", {"state": "open", "per_page": 100})
            sec["dependabot"] = severity_counts(alerts, lambda a: a["security_advisory"]["severity"])
            sec["dependabot_runtime"] = sum(
                1 for a in alerts if a.get("dependency", {}).get("scope") == "runtime"
            )
            sec["dependabot_new"] = sum(1 for a in alerts if a["created_at"][:10] >= since)
        except Exception as e:  # noqa: BLE001
            result["errors"][f"{repo}.dependabot"] = str(e)[:200]
        try:
            alerts = paged(f"/repos/{OWNER}/{repo}/code-scanning/alerts", {"state": "open"})
            sec["code_scanning"] = severity_counts(
                alerts, lambda a: a["rule"].get("security_severity_level") or a["rule"].get("severity")
            )
        except Exception as e:  # noqa: BLE001
            result["errors"][f"{repo}.code_scanning"] = str(e)[:200]
        try:
            info = get(f"/repos/{OWNER}/{repo}").get("security_and_analysis") or {}
            sec["settings"] = {k: v.get("status") for k, v in info.items()}
        except Exception as e:  # noqa: BLE001
            result["errors"][f"{repo}.settings"] = str(e)[:200]
        result["security"][repo] = sec
    for repo, workflow in (
        ("Donggree-BE", "uptime.yml"),
        ("Donggree-BE", "deploy.yml"),
        ("Donggree-FE", "deploy.yml"),
        ("Donggree-BE", "db-backup.yml"),
    ):
        try:
            result["runs"][f"{repo}/{workflow}"] = runs(repo, workflow, since)
        except Exception as e:  # noqa: BLE001
            result["errors"][f"{repo}/{workflow}"] = str(e)[:200]
    os.makedirs(os.path.dirname(out_path) or ".", exist_ok=True)
    with open(out_path, "w", encoding="utf-8") as f:
        json.dump(result, f, ensure_ascii=False, indent=2)
    print(f"GitHub: 레포 {len(result['security'])}개, 실행 기록 {len(result['runs'])}개, 실패 {len(result['errors'])}개")


if __name__ == "__main__":
    main(sys.argv[1] if len(sys.argv) > 1 else "out/github.json")
