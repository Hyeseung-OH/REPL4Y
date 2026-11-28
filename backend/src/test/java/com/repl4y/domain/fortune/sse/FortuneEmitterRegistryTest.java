package com.repl4y.domain.fortune.sse;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.repl4y.domain.fortune.controller.FortuneController;
import com.repl4y.domain.fortune.dto.response.FortuneResponse;
import com.repl4y.domain.fortune.service.FortuneService;
import com.repl4y.global.config.AppConfig;
import jakarta.servlet.AsyncEvent;
import jakarta.servlet.AsyncListener;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.mock.web.MockAsyncContext;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.asyncDispatch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class FortuneEmitterRegistryTest {

    private static final String HASH = "fortune:test";
    private static final long WAIT_MS = 2_000L;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final FortuneResponse response = FortuneResponse.of(null, "CLAUDE", List.of());
    private final CountDownLatch release = new CountDownLatch(1);

    private ThreadPoolTaskExecutor executor;
    private ValueOperations<String, String> valueOperations;
    private FortuneEmitterRegistry registry;
    private MockMvc mockMvc;
    private String cachedJson;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() throws Exception {
        // 운영 설정 그대로의 스레드 풀 (core 5, max 10, queue 20)
        executor = (ThreadPoolTaskExecutor) new AppConfig(null, null, null).fortuneTaskExecutor();
        StringRedisTemplate redisTemplate = mock(StringRedisTemplate.class);
        valueOperations = mock(ValueOperations.class);
        when(redisTemplate.opsForValue()).thenReturn(valueOperations);
        registry = new FortuneEmitterRegistry(redisTemplate, objectMapper);
        mockMvc = MockMvcBuilders
                .standaloneSetup(new FortuneController(mock(FortuneService.class), registry))
                .build();
        cachedJson = objectMapper.writeValueAsString(response);
    }

    @AfterEach
    void tearDown() {
        release.countDown();
        executor.shutdown();
    }

    @Test
    @DisplayName("분석 5건이 실행 중이어도 완료된 결과는 바로 전달된다")
    void register_sendsCompletedResultWhileCoreThreadsAreBusy() throws Exception {
        when(valueOperations.get(HASH)).thenReturn(cachedJson);
        occupy(5);

        MvcResult stream = openStream();
        boolean whileBusy = receivesResult(stream);
        release.countDown();
        boolean afterRelease = receivesResult(stream);

        System.out.printf("coreBusy: receivedWhileBusy=%s, receivedAfterRelease=%s%n", whileBusy, afterRelease);
        assertThat(whileBusy).isTrue();
    }

    @Test
    @DisplayName("스레드 풀이 가득 차도 완료된 결과는 바로 전달된다")
    void register_sendsCompletedResultWhilePoolIsSaturated() throws Exception {
        when(valueOperations.get(HASH)).thenReturn(cachedJson);
        occupy(30);

        MvcResult stream = openStream();
        boolean whileSaturated = receivesResult(stream);
        release.countDown();
        boolean afterDrain = receivesResult(stream);

        System.out.printf("saturated: receivedWhileSaturated=%s, receivedAfterDrain=%s%n", whileSaturated, afterDrain);
        assertThat(whileSaturated).isTrue();
    }

    @Test
    @DisplayName("Redis 조회 직후 분석이 끝나도 결과가 전달된다")
    void register_doesNotLoseResultCompletedDuringRegistration() throws Exception {
        AtomicBoolean completed = new AtomicBoolean();
        when(valueOperations.get(HASH)).thenAnswer(invocation -> {
            if (completed.compareAndSet(false, true)) {
                // 조회 결과는 비어 있고, 반환하기 직전에 분석이 끝난다 (Redis 적재 → sendResult)
                registry.sendResult(HASH, response);
                return null;
            }
            return cachedJson;
        });

        boolean received = receivesResult(openStream());

        System.out.printf("completedDuringRegister: received=%s%n", received);
        assertThat(received).isTrue();
    }

    @Test
    @DisplayName("sendResult와 Redis 조회가 모두 결과를 찾아도 정상 종료로 한 번 전달된다")
    void register_completesNormallyWhenBothPathsSeeResult() throws Exception {
        AtomicBoolean completed = new AtomicBoolean();
        when(valueOperations.get(HASH)).thenAnswer(invocation -> {
            if (completed.compareAndSet(false, true)) {
                // 조회 직전에 분석이 끝난다. sendResult가 호출되고 조회 결과도 있다
                registry.sendResult(HASH, response);
            }
            return cachedJson;
        });

        MvcResult stream = openStream();
        boolean received = receivesResult(stream);
        Object asyncResult = stream.getAsyncResult(WAIT_MS);

        System.out.printf("bothPathsSeeResult: received=%s, asyncResult=%s%n", received, asyncResult);
        assertThat(received).isTrue();
        assertThat(asyncResult).isNull();   // 오류로 종료되면 예외 객체가 담긴다
        assertThat(stream.getResponse().getContentAsString()).containsOnlyOnce("event:result");
    }

    @Test
    @DisplayName("SSE가 타임아웃되면 200 응답으로 error 이벤트를 보낸다")
    void stream_sendsErrorEventOnTimeout() throws Exception {
        MvcResult stream = openStream();

        // 서블릿 컨테이너가 타임아웃 때 하는 것처럼 리스너를 호출한다
        MockAsyncContext asyncContext = (MockAsyncContext) stream.getRequest().getAsyncContext();
        for (AsyncListener listener : asyncContext.getListeners()) {
            listener.onTimeout(new AsyncEvent(asyncContext));
        }
        stream.getAsyncResult(WAIT_MS);

        MvcResult response = mockMvc.perform(asyncDispatch(stream))
                .andExpect(status().isOk())
                .andReturn();

        assertThat(response.getResponse().getContentType()).startsWith("text/event-stream");
        assertThat(response.getResponse().getContentAsString(StandardCharsets.UTF_8))
                .isEqualTo("event:error\ndata:분석 시간이 초과되었습니다. 다시 시도해 주세요.\n\n");
    }

    private void occupy(int tasks) {
        for (int i = 0; i < tasks; i++) {
            executor.execute(() -> {
                try {
                    release.await(30, TimeUnit.SECONDS);
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            });
        }
    }

    private MvcResult openStream() throws Exception {
        return mockMvc.perform(get("/api/v1/fortune/stream/{hash}", HASH))
                .andExpect(request().asyncStarted())
                .andReturn();
    }

    private boolean receivesResult(MvcResult stream) throws Exception {
        long deadline = System.currentTimeMillis() + WAIT_MS;
        while (System.currentTimeMillis() < deadline) {
            if (stream.getResponse().getContentAsString().contains("event:result")) return true;
            Thread.sleep(20);
        }
        return false;
    }
}
