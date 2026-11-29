import { check } from 'k6';
import { Counter } from 'k6/metrics';
import { prepareStub, analyze, newLatitude } from './common.js';

// 서로 다른 50건을 동시에 보낸다. 수용 한도는 max 10 + queue 20 = 30건.
const accepted = new Counter('accepted');
const rejected = new Counter('rejected');

export const options = {
  scenarios: { burst: { executor: 'per-vu-iterations', vus: 50, iterations: 1 } },
  thresholds: { checks: ['rate==1'], accepted: ['count==30'], rejected: ['count==20'] },
};

export function setup() {
  prepareStub();
  return { latitude: newLatitude() };
}

export default function (data) {
  const res = analyze(__VU, data.latitude);
  const isPending = res.status === 200 && res.json('data.cacheSource') === 'PENDING';
  const isBusy = res.status === 429 && res.json('code') === 'SRV001';
  if (isPending) accepted.add(1);
  if (isBusy) rejected.add(1);
  check(res, { 'PENDING 또는 SRV001': () => isPending || isBusy });
}
