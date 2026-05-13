package com.repl4y.domain.ratelimit.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Value;

import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
// Rate Limit 핵심 로직, 슬라이딩 윈도우 방식
public class RateLimitService {

    private final StringRedisTemplate redisTemplate;

    @Value("${rate-limit.window-seconds}")
    private long windowSeconds;

    @Value("${rate-limit.max-requests}")
    private long maxRequests;


    public boolean isAllowed(String clientIp) {
        String key = "rate-limit:" + clientIp;
        long nowMicros = System.currentTimeMillis() * 1000 + (System.nanoTime() % 1000);
        long windowStart = System.currentTimeMillis() - (windowSeconds * 1000);

        // 윈도우 밖 오래된 요청 제거
        redisTemplate.opsForZSet().removeRangeByScore(key, 0, windowStart);

        // 현재 윈도우 내 요청 수 확인
        Long count = redisTemplate.opsForZSet().zCard(key);
        if (count != null && count >= maxRequests) {
            return false;
        }

        // 현재 요청 기록 (score = 현재 ms, member = 고유값)
        redisTemplate.opsForZSet().add(key, String.valueOf(nowMicros), System.currentTimeMillis());

        // 키 만료 설정, 메모리 누수 방지용
        redisTemplate.expire(key, windowSeconds * 2, TimeUnit.SECONDS);

        return true;
    }
}
