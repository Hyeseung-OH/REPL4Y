import http from 'k6/http';
import { BASE_URL, prepareStub, claudeCallCount, analyze } from '../../k6/common.js';

// 저장용 입력(1~30번) STORED건과 새 입력(31번부터) NEW건을 동시에 보낸다. 판정하지 않고 모두 기록한다.
const STORED = Number(__ENV.STORED);
const NEW = Number(__ENV.NEW);
const LATITUDE = 37.5; // 조건마다 데이터를 새로 만들므로 고정해도 처음에는 저장된 결과가 없다

export const options = {
  scenarios: { burst: { executor: 'per-vu-iterations', vus: STORED + NEW, iterations: 1 } },
};

export function setup() {
  prepareStub();
}

export default function () {
  const stored = __VU <= STORED;
  const index = stored ? __VU : 30 + __VU - STORED;
  const start = Date.now();
  const res = analyze(index, LATITUDE);
  const ms = Date.now() - start;
  const body = parse(res.body);
  const data = (body && body.data) || {};

  let sse = 'sse=- sse_status=- sse_ms=-';
  if (data.cacheSource === 'PENDING') {
    const stream = http.get(`${BASE_URL}/api/v1/fortune/stream/${data.hash}`, { timeout: '145s' });
    const text = stream.body || '';
    const event = text.includes('event:result') ? 'result' : text.includes('event:error') ? 'error' : 'none';
    sse = `sse=${event} sse_status=${stream.status} sse_ms=${Date.now() - start}`;
  }
  console.log(`RECORD kind=${stored ? 'stored' : 'new'} hash=${data.hash || '-'} status=${res.status} code=${(body && body.code) || '-'} source=${data.cacheSource || '-'} ms=${ms} ${sse}`);
}

export function teardown() {
  console.log(`CLAUDE_CALLS ${claudeCallCount()}`);
}

function parse(text) {
  try {
    return JSON.parse(text);
  } catch (e) {
    return null;
  }
}
