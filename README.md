# REPL4Y

> 사주·자미두수·서양 점성술 데이터를 AI로 분석해, 나에게 맞는 음악 3곡을 추천하는 서비스

<p align="center">
  <img src="docs/images/REPL4Y-UI-2.png" width="800" alt="REPL4Y 대문">
</p>

## 목차
- [프로젝트 개요](#프로젝트-개요)
- [개발 정보](#개발-정보)
- [핵심 기능](#핵심-기능)
- [시연 영상](#시연-영상)
- [시스템 아키텍처](#시스템-아키텍처)
- [기술 스택](#기술-스택)
- [사용한 외부 API](#사용한-외부-api)
- [시작하기](#시작하기)
- [오픈소스 라이선스](#오픈소스-라이선스)

## 프로젝트 개요
REPL4Y(이하 리플레이)는 사주팔자, 자미두수, 서양 점성술의 분석 결과를 색과 음악으로 제공하는 감성 큐레이션 서비스입니다.
사용자가 생년월일, 출생 시각, 출생지를 입력하면 AI가 세 가지 분석을 종합하여 사용자에게 어울리는 색상 하나와 서로 다른 장르의 음악 세 곡을 추천합니다.

### 읽는 운세에서, 듣는 운세로

운세는 자기 자신을 이해하고자 하는 관심에서 출발하지만, 그 결과는 대개 생소한 용어와 긴 해설로 전달됩니다.
이로 인해 사용자가 내용을 직관적으로 이해하기 어렵고, 일회성 열람에 그치기 쉽습니다.

리플레이는 분석 결과를 색과 음악이라는 감각적인 언어로 전환합니다.
사용자는 전문 지식 없이도 결과를 직관적으로 받아들일 수 있으며, 추천된 음악을 감상하면서 경험을 이어 갈 수 있습니다.
이를 통해 리플레이는 운세를 일회성 정보가 아닌, 다시 찾게 되는 경험으로 확장하고자 합니다.

## 개발 정보
- 개인 프로젝트
- 1차 개발: 2026.05 ~ 2026.06
- 기능 개선: 2026.11

## 핵심 기능

### 1. 출생 정보 입력 (대화형)
<p align="center"><img src="docs/images/REPL4Y-UI-3.png" width="600" alt="출생 정보 입력"></p>

- 채팅 형식으로 양력 생년월일, 태어난 시간(모름 선택 가능), 성별, 출생 지역을 입력합니다.
- 입력한 정보로 사주, 자미두수, 서양 점성술 차트를 계산합니다.

### 2. AI 분석과 실시간 결과 전달
<p align="center"><img src="docs/images/REPL4Y-UI-4.png" width="600" alt="차트 계산과 분석"></p>

- 분석은 시간이 걸리므로 비동기로 처리하고, 완료되면 SSE로 결과를 전달합니다.
- 같은 입력은 Redis와 DB에 저장된 결과를 바로 돌려줍니다.
- 멀티 인스턴스에서도 결과가 전달되도록 Redis Pub/Sub으로 SSE를 발행합니다.

### 3. 장르별 음악 추천
<p align="center"><img src="docs/images/REPL4Y-UI-6.png" width="600" alt="장르별 음악 추천"></p>

- 성향에 맞는 장르 3개와 설명, 곡 1곡씩을 추천합니다.
- Last.fm으로 곡을 고르고 YouTube Data API로 공식 영상 여부를 검증해, "YouTube 듣기"로 바로 재생합니다.

### 4. 결과 저장
<p align="center"><img src="docs/images/REPL4Y-UI-7.png" width="600" alt="결과 이미지 저장"></p>

- 추천 결과를 이미지(1080×1920)로 저장해 공유할 수 있습니다.

## 시연 영상
<p align="center">
  <a href="https://youtu.be/-wDPIE_AzqI">
    <img src="https://img.youtube.com/vi/-wDPIE_AzqI/0.jpg" width="600" alt="REPL4Y 시연 영상">
  </a>
</p>

## 시스템 아키텍처
```text
Client (Next.js)
  │  POST /api/v1/fortune/analyze
  ▼
Spring Boot ── Redis(캐시) ─ MySQL(저장)
  │ @Async
  ├─ Claude API        분석 → 장르 3개
  ├─ Last.fm API       장르별 곡 후보
  └─ YouTube Data API  영상 검증
  │
  └─ Redis Pub/Sub → 각 인스턴스 → SSE (GET /api/v1/fortune/stream/{hash})
```

## 기술 스택
```text
/* Backend */
Java 21, Spring Boot 4, Spring Data JPA, MySQL, Redis, SSE
springdoc-openapi (Swagger UI), Apache HttpClient 5

/* Frontend */
Next.js 16, React 19, TypeScript, @orrery/core (차트 계산)

/* External APIs */
Claude API, Last.fm API, YouTube Data API v3

/* DevOps & Tools */
Docker Compose (Redis), Gradle
```

## 사용한 외부 API
| API | 용도 |
|---|---|
| Claude API (Anthropic) | 차트 데이터를 해석해 장르 3개와 설명, 무드 태그 생성 |
| Last.fm API | 장르·무드 태그로 곡 후보 조회 |
| YouTube Data API v3 | 곡의 영상을 검색하고 공식 영상 여부를 검증 |

## 시작하기

### 사전 준비
- Java 21, Node.js, Docker, MySQL

### 1. Redis 실행
```bash
cd backend
docker compose up -d
```

### 2. 백엔드 실행
`backend/.env`에 다음 값을 설정합니다.
```env
DB_URL=jdbc:mysql://localhost:3306/<db-name>
DB_USERNAME=your-username
DB_PASSWORD=your-password
CLAUDE_API_KEY=your-key
LASTFM_API_KEY=your-key
YOUTUBE_API_KEY=your-key
FORTUNE_CACHE_SALT=your-salt
FORTUNE_SYSTEM_PROMPT=your-prompt
# 선택: REDIS_HOST, REDIS_PORT, REDIS_PASSWORD, CORS_ALLOWED_ORIGINS
```
```bash
./gradlew bootRun
```
Swagger UI: http://localhost:8080/swagger-ui.html

`FORTUNE_SYSTEM_PROMPT`의 실제 프롬프트는 공개하지 않습니다.
실행용 예시는 [docs/sample-prompt.md](docs/sample-prompt.md), 설계 요약은 [docs/prompt-design.md](docs/prompt-design.md)를 참고하세요.

### 3. 프론트엔드 실행
```bash
cd frontend
npm install
npm run dev
```
http://localhost:3000 (API 주소: `NEXT_PUBLIC_API_BASE_URL`, 기본값 `http://localhost:8080`)

## 오픈소스 라이선스
프론트엔드는 출생 차트 계산에 [`@orrery/core`](https://github.com/rath/orrery) 0.6.0을 사용합니다.

이 라이브러리는 MIT 라이선스이며, Copyright (c) 2026 Jang-Ho Hwang 입니다.
