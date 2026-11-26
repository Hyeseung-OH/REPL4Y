package com.repl4y.domain.ratelimit.service;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.redis.test.autoconfigure.DataRedisTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;

// 실행 중인 Redis가 필요하다.
@DataRedisTest(properties = {
        "rate-limit.window-seconds=60",
        "rate-limit.max-requests=5"
})
@Import(RateLimitService.class)
class RateLimitServiceConcurrencyTest {

    private static final int ROUNDS = 100;
    private static final int CONCURRENT_REQUESTS = 20;

    @Autowired
    private RateLimitService rateLimitService;

    @Autowired
    private StringRedisTemplate redisTemplate;

    @Test
    @DisplayName("같은 IP로 동시에 20번 호출해도 5번만 통과한다")
    void isAllowed_allowsOnlyMaxRequestsUnderConcurrency() throws Exception {
        // key: 라운드당 통과 수, value: 라운드 수
        Map<Integer, Integer> allowedDistribution = new TreeMap<>();
        // key: 통과했지만 ZSET에 남지 않은 수, value: 라운드 수
        Map<Long, Integer> lostDistribution = new TreeMap<>();

        ExecutorService executor = Executors.newFixedThreadPool(CONCURRENT_REQUESTS);

        try {
            for (int round = 0; round < ROUNDS; round++) {
                String clientIp = "test-" + UUID.randomUUID();
                String key = "rate-limit:" + clientIp;

                int allowed = callConcurrently(executor, clientIp);
                Long recorded = redisTemplate.opsForZSet().zCard(key);
                redisTemplate.delete(key);

                allowedDistribution.merge(allowed, 1, Integer::sum);
                lostDistribution.merge(allowed - recorded, 1, Integer::sum);
            }
        } finally {
            executor.shutdownNow();
        }

        System.out.printf("rounds=%d, concurrency=%d, allowedDistribution=%s, lostDistribution=%s%n",
                ROUNDS, CONCURRENT_REQUESTS, allowedDistribution, lostDistribution);

        assertThat(allowedDistribution).containsOnly(entry(5, ROUNDS));
        assertThat(lostDistribution).containsOnly(entry(0L, ROUNDS));
    }

    private int callConcurrently(ExecutorService executor, String clientIp) throws Exception {
        CountDownLatch ready = new CountDownLatch(CONCURRENT_REQUESTS);
        CountDownLatch start = new CountDownLatch(1);
        List<Future<Boolean>> results = new ArrayList<>();

        for (int i = 0; i < CONCURRENT_REQUESTS; i++) {
            results.add(executor.submit(() -> {
                ready.countDown();
                start.await();
                return rateLimitService.isAllowed(clientIp);
            }));
        }

        assertThat(ready.await(5, TimeUnit.SECONDS)).isTrue();
        start.countDown();

        int allowed = 0;

        for (Future<Boolean> result : results) {
            if (result.get(10, TimeUnit.SECONDS)) allowed++;
        }

        return allowed;
    }
}
