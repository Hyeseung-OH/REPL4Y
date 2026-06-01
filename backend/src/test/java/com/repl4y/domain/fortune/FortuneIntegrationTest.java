package com.repl4y.domain.fortune;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.repl4y.domain.fortune.dto.request.FortuneRequest;
import com.repl4y.domain.fortune.dto.response.FortuneResponse;
import com.repl4y.domain.fortune.service.FortuneAsyncService;
import com.repl4y.domain.fortune.service.FortuneService;
import com.repl4y.domain.lastfm.service.LastFmService;
import com.repl4y.domain.youtube.service.YouTubeService;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

@Slf4j
@SpringBootTest
@ActiveProfiles("local")
class FortuneIntegrationTest {

    @Autowired FortuneService fortuneService;
    @Autowired FortuneAsyncService fortuneAsyncService;
    @Autowired LastFmService lastFmService;
    @Autowired YouTubeService youTubeService;
    @Autowired ObjectMapper objectMapper;

    // ──────────────────────────────────────────────
    // 1. Last.fm 단독 테스트
    // ──────────────────────────────────────────────
    @Test
    @DisplayName("Last.fm - moodEn 태그로 곡 조회")
    void lastFm_pickRandomTrack_mood() {
        String track = lastFmService.pickRandomTrack(
                List.of("melancholic", "dreamy", "atmospheric"),
                List.of("indie", "alternative", "folk")
        );
        log.info("Last.fm 결과: {}", track);
        assertThat(track).isNotNull();
    }

    @Test
    @DisplayName("Last.fm - 존재하지 않는 태그는 다음 태그로 fallback")
    void lastFm_pickRandomTrack_fallback() {
        String track = lastFmService.pickRandomTrack(
                List.of("태그없음xyzxyz123", "dreamy"),
                List.of("indie")
        );
        log.info("Last.fm fallback 결과: {}", track);
        assertThat(track).isNotNull();
    }

    @Test
    @DisplayName("Last.fm - 모든 태그 실패 시 null 반환")
    void lastFm_pickRandomTrack_allFail() {
        String track = lastFmService.pickRandomTrack(
                List.of("태그없음xyzxyz123"),
                List.of("태그없음abcabc456")
        );
        log.info("Last.fm 전체 실패 결과: {}", track);
        assertThat(track).isNull();
    }

    // ──────────────────────────────────────────────
    // 2. YouTube 단독 테스트
    // ──────────────────────────────────────────────
    @Test
    @DisplayName("YouTube - 곡명으로 영상 URL 조회")
    void youtube_getVideoUrl_success() {
        YouTubeService.VideoResult result = youTubeService.getVideo("Radiohead - Creep");
        log.info("YouTube URL: {}", result != null ? result.getVideoUrl() : null);
        log.info("YouTube videoId: {}", result != null ? result.getVideoId() : null);
        assertThat(result).isNotNull();
        assertThat(result.getVideoUrl()).startsWith("https://www.youtube.com/watch?v=");
        assertThat(result.getVideoId()).isNotBlank();
    }

    @Test
    @DisplayName("YouTube - track null 입력 시 null 반환")
    void youtube_getVideoUrl_nullInput() {
        YouTubeService.VideoResult result = youTubeService.getVideo(null);
        assertThat(result).isNull();
    }

    // ──────────────────────────────────────────────
    // 3. Last.fm → YouTube 연계 테스트
    // ──────────────────────────────────────────────
    @Test
    @DisplayName("Last.fm 곡 조회 후 YouTube URL 획득까지 전체 흐름")
    void lastFm_to_youtube_flow() {
        String track = lastFmService.pickRandomTrack(
                List.of("melancholic", "dreamy"),
                List.of("indie", "alternative")
        );
        log.info("Last.fm 곡: {}", track);
        assertThat(track).isNotNull();

        YouTubeService.VideoResult result = youTubeService.getVideo(track);
        log.info("YouTube URL: {}", result != null ? result.getVideoUrl() : null);
        log.info("YouTube videoId: {}", result != null ? result.getVideoId() : null);
        if (result != null) {
            assertThat(result.getVideoUrl()).startsWith("https://www.youtube.com/watch?v=");
            assertThat(result.getVideoId()).isNotBlank();
        }
    }

    // ──────────────────────────────────────────────
    // 4. 전체 흐름 통합 테스트 (실제 Claude API 호출)
    // ──────────────────────────────────────────────
    @Test
    @DisplayName("전체 흐름 - Claude → Last.fm → YouTube")
    void fullFlow_analyze() throws Exception {
        FortuneRequest request = buildTestRequest();

        // 첫 요청 — PENDING 반환
        FortuneResponse pending = fortuneService.startAnalysis(request);
        log.info("첫 응답 cacheSource: {}", pending.getCacheSource());
        assertThat(pending.getCacheSource()).isEqualTo("PENDING");
        assertThat(pending.getHash()).isNotNull();

        // 비동기 분석 완료 대기 (Claude 응답 최대 60초)
        String cacheKey = pending.getHash();
        FortuneResponse result = null;
        for (int i = 0; i < 60; i++) {
            TimeUnit.SECONDS.sleep(1);
            FortuneResponse poll = fortuneService.startAnalysis(request);
            if (!"PENDING".equals(poll.getCacheSource())) {
                result = poll;
                break;
            }
            log.info("대기 중... {}초", i + 1);
        }

        assertThat(result).isNotNull();
        log.info("cacheSource: {}", result.getCacheSource());
        log.info("track: {}", result.getTrack());
        log.info("videoUrl: {}", result.getVideoUrl());

        // FortuneResult 검증
        assertThat(result.getResult()).isNotNull();
        assertThat(result.getResult().getColor().getDescription()).isNotNull();
        assertThat(result.getResult().getColor().getHex()).isNotNull();
        assertThat(result.getResult().getColor().getName()).isNotNull();
        assertThat(result.getResult().getPlace().getDescription()).isNotNull();
        assertThat(result.getResult().getPlace().getName()).isNotNull();
        assertThat(result.getResult().getMusic()).isNotNull();
        assertThat(result.getResult().getMusic().getMoodEn()).isNotEmpty();
        assertThat(result.getResult().getMusic().getMoodKo()).isNotEmpty();
        assertThat(result.getResult().getMusic().getGenres()).isNotEmpty();
        assertThat(result.getVideoId()).isNotBlank();

        // 응답 전체 출력
        log.info("전체 응답:\n{}", objectMapper.writerWithDefaultPrettyPrinter()
                .writeValueAsString(result));
    }

    @Test
    @DisplayName("두 번째 요청 - Redis 캐시 히트 검증")
    void secondRequest_redisCacheHit() throws Exception {
        FortuneRequest request = buildTestRequest();

        // 첫 요청으로 캐시 적재 (이미 fullFlow 테스트 후라면 바로 히트)
        FortuneResponse first = fortuneService.startAnalysis(request);
        if ("PENDING".equals(first.getCacheSource())) {
            // 아직 분석 안 됐으면 대기
            TimeUnit.SECONDS.sleep(30);
        }

        FortuneResponse second = fortuneService.startAnalysis(request);
        log.info("두 번째 요청 cacheSource: {}", second.getCacheSource());
        assertThat(second.getCacheSource()).isEqualTo("REDIS");
        assertThat(second.getTrack()).isNotNull();
        assertThat(second.getVideoUrl()).isNotNull();
        assertThat(second.getVideoId()).isNotNull();
    }

    // ──────────────────────────────────────────────
    // 테스트용 요청 데이터
    // ──────────────────────────────────────────────
    private FortuneRequest buildTestRequest() throws Exception {
        String json = """
                {
                  "user": {
                    "birthDate": "1995-03-15",
                    "birthHour": 14,
                    "birthMinute": 30,
                    "gender": "M",
                    "birthPlace": {
                      "latitude": 37.5665,
                      "longitude": 126.9780
                    }
                  },
                  "astroData": {
                    "saju": "일간: 甲木, 월지: 卯木, 연지: 亥水, 시지: 未土, 오행분포: 木3 水2 土1 火0 金0",
                    "ziwei": "명궁: 天機星, 복덕궁: 太陰星, 재백궁: 武曲星, 관록궁: 紫微星",
                    "natal": "태양: 물고기자리 24도, 달: 전갈자리 12도, 금성: 양자리 8도, 상승궁: 사자자리"
                  }
                }
                """;
        return objectMapper.readValue(json, FortuneRequest.class);
    }
}