package com.repl4y.domain.fortune.service;

import com.repl4y.domain.fortune.client.ClaudeClient;
import com.repl4y.domain.fortune.dto.request.FortuneRequest;
import com.repl4y.domain.fortune.dto.response.FortuneResult;
import com.repl4y.domain.fortune.prompt.PromptBuilder;
import com.repl4y.domain.fortune.repository.FortuneRepository;
import com.repl4y.domain.fortune.sse.FortuneEmitterRegistry;
import com.repl4y.global.config.AppConfig;
import com.repl4y.global.config.ClaudeConfig;
import com.repl4y.global.config.LastFmConfig;
import com.repl4y.global.config.YoutubeConfig;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.data.redis.test.autoconfigure.DataRedisTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.ThreadPoolExecutor;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.RETURNS_DEEP_STUBS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockingDetails;
import static org.mockito.Mockito.when;

// 실행 중인 Redis가 필요하다. Claude는 mock이라 실제 호출하지 않는다.
@DataRedisTest
@EnableConfigurationProperties({ClaudeConfig.class, LastFmConfig.class, YoutubeConfig.class})
@Import({AppConfig.class, FortuneService.class, FortuneAsyncService.class})
class FortuneServiceRejectionTest {

    private static final int MAX_POOL_SIZE = 10;
    private static final int QUEUE_CAPACITY = 20;

    @Autowired
    private FortuneService fortuneService;

    @Autowired
    private StringRedisTemplate redisTemplate;

    @Autowired
    @Qualifier("fortuneTaskExecutor")
    private Executor fortuneTaskExecutor;

    @MockitoBean
    private ClaudeClient claudeClient;
    @MockitoBean
    private PromptBuilder promptBuilder;
    @MockitoBean
    private FortuneRepository fortuneRepository;
    @MockitoBean
    private FortunePersistenceService fortunePersistenceService;
    @MockitoBean
    private FortuneCacheService fortuneCacheService;
    @MockitoBean
    private FortuneEmitterRegistry emitterRegistry;
    @MockitoBean
    private MusicRecommendationService musicRecommendationService;

    private final CountDownLatch claudeBlocker = new CountDownLatch(1);
    private final String keyPrefix = "test-" + UUID.randomUUID() + "-";
    private final List<String> pendingKeys = new ArrayList<>();

    @AfterEach
    void tearDown() {
        claudeBlocker.countDown();
        awaitIdle();
        redisTemplate.delete(pendingKeys);
    }

    @Test
    @DisplayName("스레드 풀에서 거절된 요청이 다시 들어오면 분석을 다시 시도한다")
    void startAnalysis_retriesAnalysisAfterRejection() throws Exception {
        when(claudeClient.call(any(), any())).thenAnswer(invocation -> {
            claudeBlocker.await();
            return FortuneResult.builder().build();
        });

        // 비동기 스레드가 mock을 호출하는 중에 stub을 추가하지 않도록 요청을 먼저 모두 만든다.
        List<FortuneRequest> fillRequests = IntStream.range(0, MAX_POOL_SIZE + QUEUE_CAPACITY)
                .mapToObj(i -> request(keyPrefix + i))
                .toList();
        String targetKey = keyPrefix + "target";
        FortuneRequest target = request(targetKey);

        // 서로 다른 요청으로 스레드와 큐를 모두 채운다.
        fillRequests.forEach(fortuneService::startAnalysis);

        assertThat(pool().getPoolSize()).isEqualTo(MAX_POOL_SIZE);
        assertThat(pool().getQueue()).hasSize(QUEUE_CAPACITY);

        String targetPendingKey = targetKey + ":pending";

        String firstRequest = outcome(target);
        Boolean pendingLeft = redisTemplate.hasKey(targetPendingKey);
        Long pendingTtl = redisTemplate.getExpire(targetPendingKey);
        String retryWhileSaturated = outcome(target);

        claudeBlocker.countDown();
        awaitIdle();

        String retryAfterDrain = outcome(target);
        Thread.sleep(2_000); // 비동기 분석이 시작됐다면 Claude 호출까지 끝날 시간
        awaitIdle();

        long targetClaudeCalls = mockingDetails(claudeClient).getInvocations().stream()
                .filter(invocation -> targetKey.equals(invocation.getArgument(1)))
                .count();

        System.out.printf(
                "firstRequest=%s, pendingLeft=%s, pendingTtlSeconds=%d, retryWhileSaturated=%s, retryAfterDrain=%s, targetClaudeCalls=%d%n",
                firstRequest, pendingLeft, pendingTtl, retryWhileSaturated, retryAfterDrain, targetClaudeCalls);

        assertThat(firstRequest).isEqualTo("REJECTED");
        assertThat(pendingLeft).isFalse();
        assertThat(retryWhileSaturated).isEqualTo("REJECTED");
        assertThat(retryAfterDrain).isEqualTo("PENDING");
        assertThat(targetClaudeCalls).isEqualTo(1);
    }

    // 캐시 키를 그대로 user prompt로 돌려줘 Claude 호출이 어느 요청의 것인지 구분한다.
    private FortuneRequest request(String cacheKey) {
        FortuneRequest request = mock(FortuneRequest.class, RETURNS_DEEP_STUBS);
        when(promptBuilder.buildCacheKey(request)).thenReturn(cacheKey);
        when(promptBuilder.buildUserPrompt(request)).thenReturn(cacheKey);
        pendingKeys.add(cacheKey + ":pending");
        return request;
    }

    private String outcome(FortuneRequest request) {
        try {
            return fortuneService.startAnalysis(request).getCacheSource();
        } catch (RejectedExecutionException e) {
            return "REJECTED";
        }
    }

    private ThreadPoolExecutor pool() {
        return ((ThreadPoolTaskExecutor) fortuneTaskExecutor).getThreadPoolExecutor();
    }

    private void awaitIdle() {
        await().atMost(Duration.ofSeconds(10))
                .until(() -> pool().getActiveCount() == 0 && pool().getQueue().isEmpty());
    }
}
