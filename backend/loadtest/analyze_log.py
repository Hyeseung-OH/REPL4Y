# 앱을 새로 띄워 한 번 실행한 로그에서 분석 처리 시간을 집계한다.
# 사용법: python loadtest/analyze_log.py <앱 로그>
import re
import sys
from datetime import datetime


def timestamp(line):
    return datetime.fromisoformat(line.split(" ", 1)[0])


def birth_date(line):
    return line.rsplit("birthDate=", 1)[1].strip()


started, finished, claude_ms = {}, {}, []
failed = 0

with open(sys.argv[1], encoding="utf-8") as log:
    for line in log:
        if "캐시 미스" in line:
            started[birth_date(line)] = timestamp(line)
        elif "비동기 분석 완료" in line:
            finished[birth_date(line)] = timestamp(line)
        elif "비동기 분석 실패" in line:
            failed += 1
        elif match := re.search(r"Claude API 호출 완료\. elapsed=(\d+)ms", line):
            claude_ms.append(int(match.group(1)))

print(f"submitted={len(started)} completed={len(finished)} failed={failed}")

if finished:
    seconds = [(finished[d] - started[d]).total_seconds() for d in finished]
    total = (max(finished.values()) - min(started.values())).total_seconds()
    print(f"total={total:.1f}s")
    print(f"per_request min={min(seconds):.1f}s max={max(seconds):.1f}s over130={sum(s > 130 for s in seconds)}")
    print(f"claude_call min={min(claude_ms)}ms max={max(claude_ms)}ms")
