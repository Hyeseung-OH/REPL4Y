# run.sh가 저장한 로그를 집계한다.
# 사용법: python collect.py <실행 디렉터리>
import re
import sys
from collections import Counter
from pathlib import Path

run = Path(sys.argv[1])
analyzed_on, connected_on = {}, {}
app_counts = {}

for path in sorted(run.glob("app*.log")):
    name = path.stem
    counts = app_counts[name] = Counter()
    for line in path.read_text(encoding="utf-8").splitlines():
        if match := re.search(r"(?:DB 저장 완료|비동기 분석 실패)\. cacheKey=(\S+)", line):
            analyzed_on[match.group(1)] = name
            counts["analyzed"] += 1
        if match := re.search(r"SSE 연결\. hash=(\S+)", line):
            connected_on[match.group(1)] = name
            counts["sse_connected"] += 1
        if " ERROR " in line:
            counts["error_lines"] += 1
        if "SSE 타임아웃" in line:
            counts["sse_timeout"] += 1
        if "즉시 push" in line:
            counts["immediate_push"] += 1

records, rejected, claude_calls = [], 0, []
for path in sorted(run.glob("k6-*.log")):
    text = path.read_text(encoding="utf-8")
    records += re.findall(r"RECORD hash=([\w:-]+) status=(\d+) received=(true|false) ms=(\d+)", text)
    rejected += len(re.findall(r"REJECTED status=", text))
    claude_calls += [int(n) for n in re.findall(r"CLAUDE_CALLS (\d+)", text)]

lost = [r for r in records if r[2] == "false"]
print(f"requests={len(records) + rejected} rejected={rejected} sse={len(records)}")
print(f"received={len(records) - len(lost)} lost={len(lost)}", end="")
print(f" loss_rate={len(lost) / len(records):.1%}" if records else "")
print(f"claude_calls={claude_calls}")
print(f"sse_status={dict(Counter(r[1] for r in records))}")

# 분석한 인스턴스와 SSE가 연결된 인스턴스의 일치 여부 x 수신 여부
table = Counter()
for key, _, received, _ in records:
    analyzer, connected = analyzed_on.get(key), connected_on.get(key)
    if analyzer is None or connected is None:
        place = "unknown"
    else:
        place = "same" if analyzer == connected else "cross"
    table[(place, "received" if received == "true" else "lost")] += 1
for (place, outcome), count in sorted(table.items()):
    print(f"instance={place} {outcome}={count}")

for outcome, flag in (("received", "true"), ("lost", "false")):
    ms = sorted(int(r[3]) for r in records if r[2] == flag)
    if ms:
        print(f"{outcome}_ms min={ms[0]} median={ms[len(ms) // 2]} max={ms[-1]}")

for name, counts in app_counts.items():
    print(name, " ".join(f"{k}={counts[k]}" for k in
                         ("analyzed", "sse_connected", "immediate_push", "sse_timeout", "error_lines")))
