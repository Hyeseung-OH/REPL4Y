package com.repl4y.domain.fortune.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.repl4y.domain.fortune.client.ClaudeClient;
import com.repl4y.domain.fortune.dto.request.FortuneRequest;
import com.repl4y.domain.fortune.dto.response.FortuneResponse;
import com.repl4y.domain.fortune.dto.response.FortuneResult;
import com.repl4y.domain.fortune.entity.Fortune;
import com.repl4y.domain.fortune.prompt.PromptBuilder;
import com.repl4y.domain.fortune.sse.FortuneEmitterRegistry;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.concurrent.TimeUnit;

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

    @Value("${fortune.cache.ttl-hours}")
    private long cacheTtlHours;

    // Claude API 호출 + 저장 + SSE push
    @Async("fortuneTaskExecutor")
    public void analyzeAsync(FortuneRequest request, String cacheKey) {
        String pendingKey = cacheKey + PENDING_SUFFIX;
        long startTime = System.currentTimeMillis();

        try {
            String systemPrompt = promptBuilder.getSystemPrompt();
            String userPrompt = promptBuilder.buildUserPrompt(request);
            FortuneResult result = claudeClient.call(systemPrompt, userPrompt);
            String resultJson = serialize(result);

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
            reloadToRedis(cacheKey, resultJson);

            long elapsed = System.currentTimeMillis() - startTime;
            log.info("비동기 분석 완료. elapsed={}ms, birthDate={}", elapsed, request.getUser().getBirthDate());

            // SSE push
            emitterRegistry.sendResult(cacheKey, FortuneResponse.of(result, "CLAUDE"));

        } catch (Exception e) {
            log.error("비동기 분석 실패. cacheKey={}", cacheKey, e);
            emitterRegistry.sendError(cacheKey, "분석 중 오류가 발생했습니다. 다시 시도해 주세요.");

        } finally {
            try { redisTemplate.delete(pendingKey); } catch (Exception ignored) {}
        }
    }

    public void reloadToRedis(String cacheKey, String resultJson) {
        try {
            redisTemplate.opsForValue().set(cacheKey, resultJson, cacheTtlHours, TimeUnit.HOURS);
        } catch (Exception e) {
            log.warn("Redis 적재 실패. 서비스 정상 동작. cacheKey={}", cacheKey, e);
        }
    }

    private String serialize(FortuneResult result) {
        try {
            return objectMapper.writeValueAsString(result);
        } catch (Exception e) {
            log.error("FortuneResult 직렬화 실패", e);
            throw new RuntimeException("직렬화 실패", e);
        }
    }
}
