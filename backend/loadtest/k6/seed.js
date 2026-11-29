import http from 'k6/http';
import { check } from 'k6';
import exec from 'k6/execution';
import { BASE_URL, prepareStub, analyze } from './common.js';

// 응답시간 측정에 쓸 결과를 미리 저장한다. 동시 10건 이하로 분석하고 끝날 때까지 기다린다.
export const options = {
  scenarios: {
    seed: { executor: 'shared-iterations', vus: 10, iterations: Number(__ENV.KEYS), maxDuration: '5m' },
  },
  thresholds: { checks: ['rate==1'] },
};

export function setup() {
  prepareStub();
}

export default function () {
  const res = analyze(exec.scenario.iterationInTest + 1, Number(__ENV.LATITUDE));
  check(res, { '200 PENDING': (r) => r.status === 200 && r.json('data.cacheSource') === 'PENDING' });
  const stream = http.get(`${BASE_URL}/api/v1/fortune/stream/${res.json('data.hash')}`, { timeout: '140s' });
  check(stream, { 'SSE result 이벤트': (r) => r.status === 200 && r.body.includes('event:result') });
}
