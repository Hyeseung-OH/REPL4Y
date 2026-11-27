import http from 'k6/http';
import { fail } from 'k6';

export const BASE_URL = __ENV.BASE_URL || 'http://localhost:8080';
const STUB_URL = __ENV.STUB_URL || 'http://localhost:8089';
const JSON_HEADERS = { headers: { 'Content-Type': 'application/json' } };

const claudeStub = JSON.parse(open('../wiremock/mappings/claude.json'));

// CLAUDE_DELAY: 'uniform'(mapping 파일 그대로) 또는 고정 지연(ms). stub 요청 기록도 비운다.
export function prepareStub() {
  const delay = __ENV.CLAUDE_DELAY || 'uniform';
  expectSuccess(http.post(`${STUB_URL}/__admin/mappings/reset`));
  expectSuccess(http.del(`${STUB_URL}/__admin/requests`));
  if (delay === 'uniform') return;
  if (!/^\d+$/.test(delay)) fail(`CLAUDE_DELAY 값 오류: ${delay}`);

  const stub = JSON.parse(JSON.stringify(claudeStub));
  delete stub.response.delayDistribution;
  stub.response.fixedDelayMilliseconds = Number(delay);
  stub.priority = 1;
  expectSuccess(http.post(`${STUB_URL}/__admin/mappings`, JSON.stringify(stub), JSON_HEADERS));
}

export function claudeCallCount() {
  const query = JSON.stringify({ method: 'POST', urlPath: '/v1/messages' });
  return http.post(`${STUB_URL}/__admin/requests/count`, query, JSON_HEADERS).json('count');
}

export function newLatitude() {
  return 30 + Math.random() * 10;
}

// index(1부터)가 다르면 생년월일이 달라져 hash도 달라진다.
export function analyze(index, latitude) {
  const month = String(Math.floor((index - 1) / 28) + 1).padStart(2, '0');
  const day = String(((index - 1) % 28) + 1).padStart(2, '0');
  const body = JSON.stringify({
    user: {
      birthDate: `2000-${month}-${day}`,
      birthHour: 12,
      birthMinute: 0,
      gender: 'F',
      birthPlace: { latitude, longitude: 126.98 },
    },
    astroData: { saju: 'stub', ziwei: 'stub', natal: 'stub' },
  });
  return http.post(`${BASE_URL}/api/v1/fortune/analyze`, body, JSON_HEADERS);
}

function expectSuccess(res) {
  if (res.status !== 200 && res.status !== 201) {
    fail(`stub 설정 실패. status=${res.status} body=${res.body}`);
  }
}
