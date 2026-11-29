import http from 'k6/http';
import { check } from 'k6';
import { Trend } from 'k6/metrics';
import { BASE_URL, prepareStub, analyze } from './common.js';

// 요청을 1건씩 보내 DB fallback, Redis 히트, 캐시 미스의 응답시간을 잰다.
// 먼저 seed.js를 같은 KEYS, LATITUDE로 실행하고 Redis(database 1)를 비워야 한다.
const KEYS = Number(__ENV.KEYS);
const WARMUP_KEYS = 100; // 집계 제외
const MISSES = 110;
const WARMUP_MISSES = 10; // 집계 제외

const dbFallback = new Trend('db_fallback', true);
const redisHit = new Trend('redis_hit', true);
const missPending = new Trend('miss_pending', true);
const missResult = new Trend('miss_result', true);

export const options = {
  vus: 1,
  iterations: 1,
  thresholds: { checks: ['rate==1'] },
  summaryTrendStats: ['count', 'avg', 'min', 'med', 'p(90)', 'p(95)', 'max'],
};

export function setup() {
  prepareStub();
}

export default function () {
  const latitude = Number(__ENV.LATITUDE);

  // 키마다 첫 요청은 DB에서 읽고 Redis에 다시 적재된다. 다음 요청은 Redis 히트다.
  for (let i = 1; i <= KEYS; i++) {
    const db = analyze(i, latitude);
    expectSource(db, 'DB');
    const redis = analyze(i, latitude);
    expectSource(redis, 'REDIS');
    if (i > WARMUP_KEYS) {
      dbFallback.add(db.timings.duration);
      redisHit.add(redis.timings.duration);
    }
  }

  // 새 hash. 결과를 받은 뒤 다음 요청을 보내 분석이 겹치지 않게 한다.
  for (let i = 1; i <= MISSES; i++) {
    const start = Date.now();
    const res = analyze(i, latitude + 20);
    expectSource(res, 'PENDING');
    const stream = http.get(`${BASE_URL}/api/v1/fortune/stream/${res.json('data.hash')}`, { timeout: '140s' });
    check(stream, { 'SSE result 이벤트': (r) => r.status === 200 && r.body.includes('event:result') });
    if (i > WARMUP_MISSES) {
      missPending.add(res.timings.duration);
      missResult.add(Date.now() - start);
    }
  }
}

function expectSource(res, source) {
  check(res, { [`200 ${source}`]: (r) => r.status === 200 && r.json('data.cacheSource') === source });
}
