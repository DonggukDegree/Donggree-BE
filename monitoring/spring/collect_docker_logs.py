"""로컬 Docker CLI에서 동그리 Spring 로그만 읽고 전용 Alloy에 전달한다."""

import datetime as dt
import json
import os
import subprocess
import sys
import time
from pathlib import Path

POLL_SECONDS = 5
FIRST_LOOKBACK_SECONDS = 600
KEEP_DAYS = 7
CONTAINER = "donggree-backend"


def collect(docker, directory):
    cursor = directory / "cursor"
    end = int(time.time()) - 2
    start = int(cursor.read_text()) if cursor.exists() else end - FIRST_LOOKBACK_SECONDS
    if end <= start:
        return

    result = subprocess.run(
        [docker, "--context", "orbstack", "logs", "--timestamps",
         "--since", str(start), "--until", str(end), CONTAINER],
        stdout=subprocess.PIPE,
        stderr=subprocess.STDOUT,
        check=True,
        timeout=20,
    )
    day = dt.datetime.now(dt.timezone.utc).date()
    spool = directory / "input" / f"spring-{day}.jsonl"
    spool.parent.mkdir(exist_ok=True)
    with spool.open("a", encoding="utf-8") as out:
        for raw in result.stdout.splitlines():
            timestamp, _, body = raw.partition(b" ")
            try:
                record = json.loads(body)
            except (ValueError, UnicodeError):
                continue
            if isinstance(record, dict) and record.get("service_name") == CONTAINER:
                record["docker_timestamp"] = timestamp.decode("ascii")
                out.write(json.dumps(record, ensure_ascii=False) + "\n")
        out.flush()
        os.fsync(out.fileno())
    temporary = cursor.with_suffix(".tmp")
    temporary.write_text(str(end))
    temporary.replace(cursor)

    for file in spool.parent.glob("spring-*.jsonl"):
        try:
            file_day = dt.date.fromisoformat(file.stem.removeprefix("spring-"))
        except ValueError:
            continue
        if (day - file_day).days >= KEEP_DAYS:
            file.unlink(missing_ok=True)


def main():
    os.umask(0o077)
    docker, directory = sys.argv[1:]
    path = Path(directory)
    while True:
        try:
            collect(docker, path)
        except (OSError, ValueError, subprocess.SubprocessError) as error:
            print(f"동그리 Spring 로그 수집 실패: {type(error).__name__}", file=sys.stderr, flush=True)
        time.sleep(POLL_SECONDS)


if __name__ == "__main__":
    main()
