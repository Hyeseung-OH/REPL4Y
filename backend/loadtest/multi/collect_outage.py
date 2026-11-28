# run-outage.sh가 저장한 로그를 집계한다.
# 사용법: python collect_outage.py <실행 디렉터리>
import re
import sys
from collections import Counter
from pathlib import Path

RECORD = re.compile(r"RECORD kind=(\w+) hash=(\S+) status=(\d+) code=(\S+) source=(\S+) ms=(\d+) "
                    r"sse=(\S+) sse_status=(\S+) sse_ms=([^\s\"]+)")
# 앱 로그에서 세는 문구 (출력 이름: 문구)
MESSAGES = {
    "error_lines": " ERROR ",
    "cache_read_fail": "Redis 조회 실패",
    "cache_write_fail": "Redis 적재 실패",
    "publish_fail": "발행 실패",
    "sse_timeout": "SSE 타임아웃",
}


def spread(values):
    ordered = sorted(values)
    return f"min={ordered[0]} median={ordered[len(ordered) // 2]} max={ordered[-1]}"


run = Path(sys.argv[1])
analyzed_on, connected_on, app_counts = {}, {}, {}

for path in sorted(run.glob("app*.log")):
    counts = app_counts[path.stem] = Counter()
    for line in path.read_text(encoding="utf-8").splitlines():
        if match := re.search(r"(?:DB 저장 완료|비동기 분석 실패)\. cacheKey=(\S+)", line):
            analyzed_on[match.group(1)] = path.stem
        if match := re.search(r"SSE 연결\. hash=(\S+)", line):
            connected_on[match.group(1)] = path.stem
        for name, text in MESSAGES.items():
            if text in line:
                counts[name] += 1

for path in sorted(run.glob("k6-*.log"), reverse=True):  # seed, main 순서
    text = path.read_text(encoding="utf-8")
    records = RECORD.findall(text)
    claude_calls = re.findall(r"CLAUDE_CALLS (\d+)", text)
    print(f"[{path.stem[3:]}] requests={len(records)} claude_calls={','.join(claude_calls)}")
    for kind in ("stored", "new"):
        rows = [r for r in records if r[0] == kind]
        if not rows:
            continue
        print(f"  {kind} n={len(rows)} status={dict(Counter(r[2] for r in rows))} "
              f"code={dict(Counter(r[3] for r in rows))} source={dict(Counter(r[4] for r in rows))}")
        print(f"  {kind} response_ms {spread(int(r[5]) for r in rows)}")
        streams = [r for r in rows if r[6] != "-"]
        if not streams:
            continue
        print(f"  {kind} sse={dict(Counter(r[6] for r in streams))} "
              f"sse_status={dict(Counter(r[7] for r in streams))}")
        # 분석한 인스턴스와 SSE가 연결된 인스턴스의 일치 여부 x 받은 이벤트
        table = Counter()
        for r in streams:
            analyzer, connected = analyzed_on.get(r[1]), connected_on.get(r[1])
            if analyzer is None or connected is None:
                place = "unknown"
            else:
                place = "same" if analyzer == connected else "cross"
            table[(place, r[6])] += 1
        for (place, event), count in sorted(table.items()):
            print(f"  {kind} instance={place} {event}={count}")
        for event in ("result", "error", "none"):
            times = [int(r[8]) for r in streams if r[6] == event]
            if times:
                print(f"  {kind} {event}_ms {spread(times)}")

for name, counts in app_counts.items():
    print(name, " ".join(f"{key}={counts[key]}" for key in MESSAGES))
