package com.repl4y.domain.ratelimit.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.QueryTimeoutException;
import org.springframework.data.redis.core.StringRedisTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class RateLimitServiceRedisOutageTest {

    @Test
    @DisplayName("Redis 호출이 실패하면 요청을 통과시킨다")
    void isAllowed_allowsRequestWhenRedisFails() {
        // 모든 호출이 실제 장애 때와 같은 예외를 던진다
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class, invocation -> {
            throw new QueryTimeoutException("Redis command timed out");
        });

        assertThat(new RateLimitService(redisTemplate).isAllowed("127.0.0.1")).isTrue();
    }
}
