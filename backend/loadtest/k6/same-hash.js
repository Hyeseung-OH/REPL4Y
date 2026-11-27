import { check, sleep } from 'k6';
import { prepareStub, analyze, newLatitude, claudeCallCount } from './common.js';

// 같은 hash로 동시에 50번 요청해도 Claude 호출은 1회여야 한다.
export const options = {
  scenarios: { burst: { executor: 'per-vu-iterations', vus: 50, iterations: 1 } },
  thresholds: { checks: ['rate==1'] },
};

export function setup() {
  prepareStub();
  return { latitude: newLatitude() };
}

export default function (data) {
  const res = analyze(1, data.latitude);
  check(res, { '200 PENDING': (r) => r.status === 200 && r.json('data.cacheSource') === 'PENDING' });
}

export function teardown() {
  sleep(35); // 가장 긴 stub 지연(30초)이 지난 뒤에 센다
  const count = claudeCallCount();
  console.log(`claudeCalls=${count}`);
  check(count, { 'Claude 호출 1회': (c) => c === 1 });
}
