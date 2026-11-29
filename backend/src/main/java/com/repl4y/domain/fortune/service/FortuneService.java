package com.repl4y.domain.fortune.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.repl4y.domain.fortune.dto.request.FortuneRequest;
import com.repl4y.domain.fortune.dto.response.FortuneResponse;
import com.repl4y.domain.fortune.entity.Fortune;
import com.repl4y.domain.fortune.prompt.PromptBuilder;
import com.repl4y.domain.fortune.repository.FortuneRepository;
import com.repl4y.global.exception.BusinessException;
import com.repl4y.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.connection.ReturnType;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
public class FortuneService {

    private static final String PENDING_SUFFIX = ":pending";
    private static final long PENDING_TTL_SECONDS = 130L;
    // 값이 내가 쓴 것일 때만 삭제한다. 진행 중인 다른 요청의 키는 지우지 않는다.
    private static final byte[] DELETE_IF_OWNER_SCRIPT =
            "if redis.call('GET', KEYS[1]) == ARGV[1] then return redis.call('DEL', KEYS[1]) end return 0"
                    .getBytes(StandardCharsets.UTF_8);

    private final PromptBuilder promptBuilder;
    private final FortuneRepository fortuneRepository;
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final FortuneAsyncService fortuneAsyncService;
    private final FortuneCacheService fortuneCacheService;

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
            fortuneCacheService.reloadToRedis(cacheKey, resultJson);

            return withCacheSource(deserialize(resultJson), "DB");
        }

        // 3. 이미 분석이 진행 중인지 확인
        String pendingKey = cacheKey + PENDING_SUFFIX;
        String pendingValue = UUID.randomUUID().toString();
        Boolean isFirstRequest;
        try {
            isFirstRequest = redisTemplate.opsForValue()
                    .setIfAbsent(pendingKey, pendingValue, PENDING_TTL_SECONDS, TimeUnit.SECONDS);
        } catch (DataAccessException e) {
            // 진행 중인지 확인할 수 없으면 중복 Claude 호출을 막기 위해 새 분석을 시작하지 않는다.
            log.warn("PENDING 설정 실패. 새 분석 차단. cacheKey={}, error={}", cacheKey, e.getMessage());
            deletePendingIfOwner(pendingKey, pendingValue);
            throw new BusinessException(ErrorCode.ANALYSIS_UNAVAILABLE);
        }

        if (!Boolean.TRUE.equals(isFirstRequest)) {
            log.info("이미 분석 진행 중. birthDate={}", request.getUser().getBirthDate());
            return FortuneResponse.pending(cacheKey);
        }

        // 4. 완전 첫 요청 - 비동기 분석 시작
        log.info("캐시 미스. Claude API 호출. birthDate={}", request.getUser().getBirthDate());
        try {
            fortuneAsyncService.analyzeAsync(request, cacheKey);
        } catch (TaskRejectedException e) {
            // 거절되면 analyzeAsync가 시작되지 않아 pending 키를 지울 곳이 여기뿐이다.
            try { redisTemplate.delete(pendingKey); } catch (Exception ignored) {}
            throw e;
        }

        return FortuneResponse.pending(cacheKey);
    }

    // 시간 초과는 실패가 아니라 결과를 모르는 것이다. 위의 SET이 Redis가 재개된 뒤 실행될 수 있어 삭제를 뒤이어 보낸다.
    // EVALSHA는 NOSCRIPT 응답을 받아야 EVAL로 다시 보내므로, 응답이 없는 상황을 위해 EVAL을 직접 보낸다.
    private void deletePendingIfOwner(String key, String value) {
        try {
            redisTemplate.execute((RedisCallback<Object>) connection -> connection.scriptingCommands().eval(
                    DELETE_IF_OWNER_SCRIPT, ReturnType.INTEGER, 1,
                    key.getBytes(StandardCharsets.UTF_8), value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ignored) {}
    }

    private FortuneResponse withCacheSource(FortuneResponse response, String cacheSource) {
        return FortuneResponse.builder()
                .result(response.getResult())
                .cacheSource(cacheSource)
                .hash(response.getHash())
                .tracks(response.getTracks())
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
