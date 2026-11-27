import http from 'k6/http';
import { check } from 'k6';
import { Counter, Trend } from 'k6/metrics';
import { BASE_URL, prepareStub, analyze, newLatitude } from './common.js';

// 서로 다른 30건을 동시에 보내고 SSE로 결과를 기다린다.
const sseResult = new Counter('sse_result');
const sseNoResult = new Counter('sse_no_result');
const timeToResult = new Trend('time_to_result', true);

export const options = {
  scenarios: { burst: { executor: 'per-vu-iterations', vus: 30, iterations: 1 } },
  thresholds: { checks: ['rate==1'] },
};

export function setup() {
  prepareStub();
  return { latitude: newLatitude() };
}

export default function (data) {
  const start = Date.now();
  const res = analyze(__VU, data.latitude);
  const ok = check(res, { '200 PENDING': (r) => r.status === 200 && r.json('data.cacheSource') === 'PENDING' });
  if (!ok) return;

  const stream = http.get(`${BASE_URL}/api/v1/fortune/stream/${res.json('data.hash')}`, { timeout: '140s' });
  if (stream.status === 200 && stream.body && stream.body.includes('event:result')) {
    sseResult.add(1);
    timeToResult.add(Date.now() - start);
  } else {
    sseNoResult.add(1);
    console.log(`no result. status=${stream.status} after=${Date.now() - start}ms error=${stream.error}`);
  }
}
