package com.repl4y.domain.ratelimit.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Value;

import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
// Rate Limit 핵심 로직, 슬라이딩 윈도우 방식
public class RateLimitService {

    // 윈도우 밖 요청 제거 → 개수 확인 → 현재 요청 기록 → 키 만료 설정을 원자적으로 실행. 통과 1, 거절 0
    // ARGV: 윈도우 시작(ms), 최대 요청 수, 현재 시각(ms), member, 키 만료(초)
    private static final RedisScript<Long> SLIDING_WINDOW_SCRIPT = RedisScript.of("""
            redis.call('ZREMRANGEBYSCORE', KEYS[1], 0, ARGV[1])
            if redis.call('ZCARD', KEYS[1]) >= tonumber(ARGV[2]) then
                return 0
            end
            redis.call('ZADD', KEYS[1], ARGV[3], ARGV[4])
            redis.call('EXPIRE', KEYS[1], ARGV[5])
            return 1
            """, Long.class);

    private final StringRedisTemplate redisTemplate;

    @Value("${rate-limit.window-seconds}")
    private long windowSeconds;

    @Value("${rate-limit.max-requests}")
    private long maxRequests;


    public boolean isAllowed(String clientIp) {
        String key = "rate-limit:" + clientIp;
        long now = System.currentTimeMillis();
        long windowStart = now - (windowSeconds * 1000);

        try {
            Long allowed = redisTemplate.execute(
                    SLIDING_WINDOW_SCRIPT,
                    List.of(key),
                    String.valueOf(windowStart),
                    String.valueOf(maxRequests),
                    String.valueOf(now),                // score = 현재 ms
                    UUID.randomUUID().toString(),       // member = 고유값
                    String.valueOf(windowSeconds * 2)   // 키 만료, 메모리 누수 방지용
            );

            return Long.valueOf(1L).equals(allowed);
        } catch (DataAccessException e) {
            // Redis 장애 때는 통과시킨다. 저장된 결과는 계속 제공하고, 비용이 드는 새 분석은 FortuneService가 막는다.
            log.warn("Rate limit 확인 실패. 요청을 통과시킴. ip={}, error={}", clientIp, e.getMessage());
            return true;
        }
    }
}
