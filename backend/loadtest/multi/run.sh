#!/usr/bin/env bash
# 사용법 (backend 폴더, Git Bash, bootJar 후): bash loadtest/multi/run.sh <A|B|C|D> <라벨>
# 조건마다 컨테이너와 데이터를 새로 만들고, 원본 로그를 docs/raw/stage2/<라벨>/<조건>에 저장한다.
set -euo pipefail

condition=${1:?조건 A|B|C|D}
label=${2:?라벨}
K6=${K6:-/c/k6.exe}

cd "$(dirname "$0")"

case $condition in
  A) export UPSTREAM=one; apps="app1";      rounds=5; script=delivery.js; expect=result ;;
  B) export UPSTREAM=two; apps="app1 app2"; rounds=5; script=delivery.js; expect=result ;;
  C) export UPSTREAM=two; apps="app1 app2"; rounds=3; script=delivery.js; expect=error ;;
  D) export UPSTREAM=one; apps="app1";      rounds=1; script=timeout.js;  expect=error ;;
  *) echo "알 수 없는 조건: $condition" >&2; exit 1 ;;
esac

out=../../docs/raw/stage2/$label/$condition
if [ -e "$out" ]; then
  echo "이미 결과가 있음: $out" >&2
  exit 1
fi
mkdir -p "$out"

docker compose down -v --remove-orphans
docker compose build app1
docker compose up -d --wait $apps redis mysql wiremock
# nginx는 upstream의 호스트 이름을 시작할 때 확인하므로 앱 다음에 띄운다
docker compose up -d --wait nginx

{
  echo "condition=$condition label=$label start=$(date -Iseconds)"
  echo "commit=$(git rev-parse HEAD)"
  git status --short -- ../../src ../../loadtest
  sha256sum ../../build/libs/repl4y-0.0.1-SNAPSHOT.jar
  docker compose images
  docker compose exec -T app1 java -version 2>&1
} > "$out/meta.txt"

for round in $(seq 1 "$rounds"); do
  echo "round $round/$rounds $(date +%T)"
  "$K6" run -e BASE_URL=http://localhost:8180 -e STUB_URL=http://localhost:8189 \
    -e CLAUDE_DELAY=10000 -e EXPECT="$expect" "k6/$script" > "$out/k6-$round.log" 2>&1 \
    || echo "k6 종료 코드 $? (round $round)" | tee -a "$out/meta.txt"
done

for app in $apps; do
  docker compose logs --no-log-prefix --no-color "$app" > "$out/$app.log" 2>&1
done
docker compose logs --no-log-prefix --no-color nginx > "$out/nginx.log" 2>&1
echo "end=$(date -Iseconds)" >> "$out/meta.txt"
docker compose down -v

python collect.py "$out" | tee "$out/summary.txt"
