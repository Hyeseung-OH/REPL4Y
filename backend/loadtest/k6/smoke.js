import http from 'k6/http';
import { check, fail } from 'k6';

// 환경 확인용. 요청 1건의 전체 흐름과 rate limit 상향을 확인한다.
export const options = {
  vus: 1,
  iterations: 1,
  thresholds: { checks: ['rate==1'] },
};

const BASE_URL = __ENV.BASE_URL || 'http://localhost:8080';
const REQUESTS = 6; // 기본 한도(60초 5회)보다 1회 많게

export default function () {
  const body = JSON.stringify({
    user: {
      birthDate: '2000-01-01',
      birthHour: 12,
      birthMinute: 0,
      gender: 'F',
      // 실행마다 새 hash가 되도록 위도를 바꾼다
      birthPlace: { latitude: 30 + Math.random() * 10, longitude: 126.98 },
    },
    astroData: { saju: 'stub', ziwei: 'stub', natal: 'stub' },
  });
  const params = { headers: { 'Content-Type': 'application/json' } };

  let hash;
  for (let i = 0; i < REQUESTS; i++) {
    const res = http.post(`${BASE_URL}/api/v1/fortune/analyze`, body, params);
    const ok = check(res, {
      'analyze 200': (r) => r.status === 200,
      'PENDING': (r) => r.json('data.cacheSource') === 'PENDING',
    });
    if (!ok) fail(`analyze 실패. status=${res.status} body=${res.body}`);
    hash = res.json('data.hash');
  }

  // 서버가 결과를 보내고 연결을 닫을 때까지 대기
  const stream = http.get(`${BASE_URL}/api/v1/fortune/stream/${hash}`, { timeout: '140s' });
  check(stream, {
    'SSE result 이벤트': (r) => r.status === 200 && r.body.includes('event:result'),
    'videoId 3개': (r) => (r.body.match(/"videoId":"stubVideo01"/g) || []).length === 3,
  });
}
