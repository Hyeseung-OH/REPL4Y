package com.repl4y.domain.fortune.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.beans.factory.annotation.Value;

import java.util.concurrent.TimeUnit;

@Slf4j
@Service
@RequiredArgsConstructor
public class FortuneCacheService {

    private final StringRedisTemplate redisTemplate;

    @Value("${fortune.cache.ttl-hours}")
    private long cacheTtlHours;

    public void reloadToRedis(String cacheKey, String resultJson) {
        try {
            redisTemplate.opsForValue().set(cacheKey, resultJson, cacheTtlHours, TimeUnit.HOURS);
        } catch (Exception e) {
            log.warn("Redis 적재 실패. 서비스 정상 동작. cacheKey={}", cacheKey, e);
        }
    }
}
