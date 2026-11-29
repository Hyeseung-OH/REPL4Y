#!/usr/bin/env bash
# Redis 장애 측정. 사용법 (backend 폴더, Git Bash, bootJar 후): bash loadtest/multi/run-outage.sh <F0~F4> <라벨>
# 조건마다 컨테이너와 데이터를 새로 만들고, 원본 로그를 docs/raw/redis-outage/<라벨>/<조건>에 저장한다.
set -euo pipefail

condition=${1:?조건 F0|F1|F2|F3|F4}
label=${2:?라벨}
K6=${K6:-/c/k6.exe}

case $condition in
  F0|F1|F2|F3|F4) ;;
  *) echo "알 수 없는 조건: $condition" >&2; exit 1 ;;
esac

cd "$(dirname "$0")"
export UPSTREAM=two

out=../../docs/raw/redis-outage/$label/$condition
if [ -e "$out" ]; then
  echo "이미 결과가 있음: $out" >&2
  exit 1
fi
mkdir -p "$out"

event() {
  echo "$(date +%T.%3N) $*" | tee -a "$out/events.txt"
}

# load <이름> <저장용 건수> <새 입력 건수>
load() {
  event "load $1 시작 stored=$2 new=$3"
  "$K6" run -e BASE_URL=http://localhost:8180 -e STUB_URL=http://localhost:8189 \
    -e CLAUDE_DELAY=10000 -e STORED="$2" -e NEW="$3" k6/outage.js > "$out/k6-$1.log" 2>&1 \
    || event "k6 종료 코드 $? ($1)"
  event "load $1 끝"
}

health() {
  for app in app1 app2; do
    result=$(docker compose exec -T "$app" curl -s -m 30 -o /dev/null -w "status=%{http_code} sec=%{time_total}" \
      http://localhost:8080/actuator/health || true)
    event "health $1 $app $result"
  done
}

# 재시작한 Redis에 두 앱이 다시 구독할 때까지 최대 90초 기다린다
restart_redis() {
  start=$(date +%s)
  docker compose start redis
  event "redis start"
  count=0
  while [ $(( $(date +%s) - start )) -lt 90 ]; do
    count=$(docker compose exec -T redis redis-cli pubsub numsub fortune:sse 2>/dev/null | tail -1 | tr -d '\r' || true)
    if [ "$count" = "2" ]; then break; fi
    sleep 1
  done
  event "subscribers=$count redis start 후 $(( $(date +%s) - start ))초"
}

# loadtest 프로파일의 Redis database 1에서 rate limit 기록 수를 남긴다
rate_limit_entries() {
  for key in $(docker compose exec -T redis redis-cli -n 1 --scan --pattern 'rate-limit:*' | tr -d '\r'); do
    event "$key entries=$(docker compose exec -T redis redis-cli -n 1 zcard "$key" | tr -d '\r')"
  done
}

docker compose down -v --remove-orphans
docker compose build app1
docker compose up -d --wait app1 app2 redis mysql wiremock
docker compose up -d --wait nginx

{
  echo "condition=$condition label=$label start=$(date -Iseconds)"
  echo "commit=$(git rev-parse HEAD)"
  git status --short -- ../../src ../../loadtest
  sha256sum ../../build/libs/repl4y-0.0.1-SNAPSHOT.jar
  docker compose images
} > "$out/meta.txt"

# 정상 상태에서 저장용 30건을 분석해 DB와 Redis에 남긴다
load seed 30 0

case $condition in
  F0)
    load main 30 30
    health after-load
    rate_limit_entries
    ;;
  F1)
    docker compose stop redis
    event "redis stop"
    sleep 5
    load main 30 30
    health during-outage
    ;;
  F2)
    docker compose pause redis
    event "redis pause"
    sleep 5
    load main 30 30
    health during-outage
    docker compose unpause redis
    event "redis unpause"
    ;;
  F3)
    load main 0 30 &
    loader=$!
    sleep 5
    docker compose stop redis
    event "redis stop"
    wait "$loader"
    health during-outage
    ;;
  F4)
    docker compose stop redis
    event "redis stop"
    sleep 60
    restart_redis
    load main 30 30
    health after-recovery
    rate_limit_entries
    ;;
esac

for service in app1 app2 nginx; do
  docker compose logs --no-log-prefix --no-color "$service" > "$out/$service.log" 2>&1
done
echo "end=$(date -Iseconds)" >> "$out/meta.txt"
docker compose down -v

python collect_outage.py "$out" | tee "$out/summary.txt"
