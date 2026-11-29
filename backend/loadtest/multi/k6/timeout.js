import http from 'k6/http';
import { BASE_URL } from '../../k6/common.js';

// 분석이 없는 hash에 SSE만 연결해 서버의 SSE 타임아웃(130초)을 기다린다.
export const options = {
  scenarios: { idle: { executor: 'per-vu-iterations', vus: 3, iterations: 1 } },
};

export default function () {
  const hash = `fortune:timeout-${Date.now()}-${__VU}`;
  const start = Date.now();
  const res = http.get(`${BASE_URL}/api/v1/fortune/stream/${hash}`, { timeout: '145s' });
  const received = !!res.body && res.body.includes('event:error');
  console.log(`RECORD hash=${hash} status=${res.status} received=${received} ms=${Date.now() - start}`);
  console.log(`BODY vu=${__VU} ${JSON.stringify(res.body)}`);
}
