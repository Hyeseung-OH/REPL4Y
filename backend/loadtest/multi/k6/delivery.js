import http from 'k6/http';
import { check, fail } from 'k6';
import { BASE_URL, prepareStub, claudeCallCount, analyze, newLatitude } from '../../k6/common.js';

// 서로 다른 30건을 동시에 보내고 SSE로 EXPECT 이벤트(result 또는 error)를 기다린다.
// 유실은 측정 대상이므로 threshold로 두지 않는다.
const STUB_URL = __ENV.STUB_URL;
const EXPECT = __ENV.EXPECT || 'result';

export const options = {
  scenarios: { burst: { executor: 'per-vu-iterations', vus: 30, iterations: 1 } },
  thresholds: { checks: ['rate==1'] },
};

export function setup() {
  prepareStub();
  if (EXPECT === 'error') {
    const stub = {
      priority: 1,
      request: { method: 'POST', urlPath: '/v1/messages' },
      response: { status: 500, fixedDelayMilliseconds: Number(__ENV.CLAUDE_DELAY) },
    };
    const res = http.post(`${STUB_URL}/__admin/mappings`, JSON.stringify(stub));
    if (res.status !== 201) fail(`stub 설정 실패. status=${res.status}`);
  }
  return { latitude: newLatitude() };
}

export default function (data) {
  const start = Date.now();
  const res = analyze(__VU, data.latitude);
  const ok = check(res, { '200 PENDING': (r) => r.status === 200 && r.json('data.cacheSource') === 'PENDING' });
  if (!ok) {
    console.log(`REJECTED status=${res.status}`);
    return;
  }

  const hash = res.json('data.hash');
  const stream = http.get(`${BASE_URL}/api/v1/fortune/stream/${hash}`, { timeout: '145s' });
  const received = stream.status === 200 && !!stream.body && stream.body.includes(`event:${EXPECT}`);
  console.log(`RECORD hash=${hash} status=${stream.status} received=${received} ms=${Date.now() - start}`);
}

export function teardown() {
  console.log(`CLAUDE_CALLS ${claudeCallCount()}`);
}
