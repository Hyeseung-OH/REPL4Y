package com.repl4y.domain.fortune.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.repl4y.domain.fortune.client.ClaudeClient;
import com.repl4y.domain.fortune.dto.request.FortuneRequest;
import com.repl4y.domain.fortune.dto.response.FortuneResponse;
import com.repl4y.domain.fortune.dto.response.FortuneResult;
import com.repl4y.domain.fortune.entity.Fortune;
import com.repl4y.domain.fortune.prompt.PromptBuilder;
import com.repl4y.domain.fortune.sse.FortuneEmitterRegistry;
import com.repl4y.domain.lastfm.service.LastFmService;
import com.repl4y.domain.youtube.service.YouTubeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class FortuneAsyncService {

    private static final String PENDING_SUFFIX = ":pending";

    private final ClaudeClient claudeClient;
    private final PromptBuilder promptBuilder;
    private final FortunePersistenceService fortunePersistenceService;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final FortuneEmitterRegistry emitterRegistry;
    private final LastFmService lastFmService;
    private final YouTubeService youTubeService;
    private final FortuneCacheService fortuneCacheService;

    // Claude API 호출 + 저장 + SSE push
    @Async("fortuneTaskExecutor")
    public void analyzeAsync(FortuneRequest request, String cacheKey) {
        String pendingKey = cacheKey + PENDING_SUFFIX;
        long startTime = System.currentTimeMillis();

        try {
            String systemPrompt = promptBuilder.getSystemPrompt();
            String userPrompt = promptBuilder.buildUserPrompt(request);
            FortuneResult result = claudeClient.call(systemPrompt, userPrompt);

            // Last.fm 장르별 곡 검색 + YouTube
            List<FortuneResponse.TrackItem> tracks = List.of();
            if (result.getMusic() != null) {
                List<String> genreEnList = result.getMusic().getGenres().stream()
                        .map(FortuneResult.Genre::getEn)
                        .toList();
                List<String> moodEnList = result.getMusic().getGenres().stream()
                        .map(FortuneResult.Genre::getMoodEn)
                        .toList();
                List<String> trackList = lastFmService.pickTrackPerGenre(genreEnList, moodEnList);

                List<FortuneResponse.TrackItem> items = new ArrayList<>();
                for (String track : trackList) {
                    String videoUrl = null;
                    String videoId = null;
                    try {
                        YouTubeService.VideoResult videoResult = youTubeService.getVideo(track);
                        videoUrl = videoResult != null ? videoResult.getVideoUrl() : null;
                        videoId  = videoResult != null ? videoResult.getVideoId()  : null;
                    } catch (Exception e) {
                        log.warn("YouTube 검색 실패. track={}, error={}", track, e.getMessage());
                    }
                    items.add(new FortuneResponse.TrackItem(track, videoUrl, videoId));
                }
                tracks = items;
            }

            FortuneResponse response = FortuneResponse.of(result, "CLAUDE", tracks);
            String resultJson = serialize(response);

            // DB 저장
            try {
                fortunePersistenceService.save(Fortune.builder()
                        .cacheKey(cacheKey)
                        .resultJson(resultJson)
                        .createdAt(LocalDateTime.now())
                        .build());
            } catch (Exception e) {
                log.error("DB 저장 최종 실패 (retry 소진). 결과는 반환. cacheKey={}", cacheKey, e);
            }

            // Redis 적재
            fortuneCacheService.reloadToRedis(cacheKey, resultJson);

            long elapsed = System.currentTimeMillis() - startTime;
            log.info("비동기 분석 완료. elapsed={}ms, birthDate={}", elapsed, request.getUser().getBirthDate());

            // SSE push
            emitterRegistry.sendResult(cacheKey, response);
        } catch (Exception e) {
            log.error("비동기 분석 실패. cacheKey={}", cacheKey, e);
            emitterRegistry.sendError(cacheKey, "분석 중 오류가 발생했습니다. 다시 시도해 주세요.");

        } finally {
            try { redisTemplate.delete(pendingKey); } catch (Exception ignored) {}
        }
    }

    private String serialize(FortuneResponse response) {
        try {
            return objectMapper.writeValueAsString(response);
        } catch (Exception e) {
            log.error("FortuneResponse 직렬화 실패", e);
            throw new RuntimeException("직렬화 실패", e);
        }
    }
}
