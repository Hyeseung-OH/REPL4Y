package com.repl4y.domain.fortune.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.repl4y.domain.fortune.dto.request.FortuneRequest;
import com.repl4y.domain.fortune.dto.response.FortuneResponse;
import com.repl4y.domain.fortune.dto.response.FortuneResult;
import com.repl4y.domain.fortune.entity.Fortune;
import com.repl4y.domain.fortune.prompt.PromptBuilder;
import com.repl4y.domain.fortune.repository.FortuneRepository;
import com.repl4y.global.exception.BusinessException;
import com.repl4y.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.util.Optional;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
public class FortuneService {

    private static final String PENDING_SUFFIX = ":pending";
    private static final long PENDING_TTL_SECONDS = 130L;

    private final PromptBuilder promptBuilder;
    private final FortuneRepository fortuneRepository;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final FortuneAsyncService fortuneAsyncService;

    @Value("${fortune.cache.ttl-hours}")
    private long cacheTtlHours;

    public FortuneResponse startAnalysis(FortuneRequest request) {
        long startTime = System.currentTimeMillis();
        log.info("사주 풀이 요청. birthDate={}", request.getUser().getBirthDate());

        String cacheKey = promptBuilder.buildCacheKey(request);

        // 1. Redis 캐시 조회
        try {
            String cachedJson = redisTemplate.opsForValue().get(cacheKey);
            if (cachedJson != null) {
                long elapsed = System.currentTimeMillis() - startTime;
                log.info("Redis 캐시 히트. elapsed={}ms, birthDate={}", elapsed, request.getUser().getBirthDate());
                return withCacheSource(deserialize(cachedJson), "REDIS");
            }
        } catch (Exception e) {
            log.warn("Redis 조회 실패. DB 조회로 fallback. cacheKey={}", cacheKey, e);
        }

        // 2. DB 조회
        Optional<Fortune> dbResult = fortuneRepository.findById(cacheKey);
        if(dbResult.isPresent()) {
            long elapsed = System.currentTimeMillis() - startTime;
            log.info("DB 캐시 히트. elapsed={}ms, birthDate={}", elapsed, request.getUser().getBirthDate());
            String resultJson = dbResult.get().getResultJson();

            // DB 히트 시 Redis 재적재
            reloadToRedis(cacheKey, resultJson);

            return withCacheSource(deserialize(resultJson), "DB");
        }

        // 3. 이미 분석이 진행 중인지 확인
        String pendingKey = cacheKey + PENDING_SUFFIX;
        Boolean isFirstRequest = redisTemplate.opsForValue()
                .setIfAbsent(pendingKey, "1", PENDING_TTL_SECONDS, TimeUnit.SECONDS);

        if (!Boolean.TRUE.equals(isFirstRequest)) {
            log.info("이미 분석 진행 중. birthDate={}", request.getUser().getBirthDate());
            return FortuneResponse.pending(cacheKey);
        }

        // 4. 완전 첫 요청 - 비동기 분석 시작
        log.info("캐시 미스. Claude API 호출. birthDate={}", request.getUser().getBirthDate());
        fortuneAsyncService.analyzeAsync(request, cacheKey);

        return FortuneResponse.pending(cacheKey);
    }

    public void reloadToRedis(String cacheKey, String resultJson) {
        try {
            redisTemplate.opsForValue().set(cacheKey, resultJson, cacheTtlHours, TimeUnit.HOURS);
        } catch (Exception e) {
            log.warn("Redis 적재 실패. 서비스 정상 동작. cacheKey={}", cacheKey, e);
        }
    }

    private FortuneResponse withCacheSource(FortuneResponse response, String cacheSource) {
        return FortuneResponse.builder()
                .result(response.getResult())
                .cacheSource(cacheSource)
                .hash(response.getHash())
                .track(response.getTrack())
                .videoUrl(response.getVideoUrl())
                .videoId(response.getVideoId())
                .build();
    }

    private FortuneResponse deserialize(String json) {
        try {
            return objectMapper.readValue(json, FortuneResponse.class);
        } catch (Exception e) {
            log.error("FortuneResponse 역직렬화 실패. json={}", json, e);
            throw new BusinessException(ErrorCode.INTERNAL_ERROR);
        }
    }
}
