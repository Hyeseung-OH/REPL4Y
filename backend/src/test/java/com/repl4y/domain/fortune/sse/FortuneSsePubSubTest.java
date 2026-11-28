package com.repl4y.domain.fortune.sse;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.repl4y.domain.fortune.controller.FortuneController;
import com.repl4y.domain.fortune.dto.response.FortuneResponse;
import com.repl4y.domain.fortune.dto.response.FortuneResult;
import com.repl4y.domain.fortune.service.FortuneService;
import com.repl4y.global.config.RedisPubSubConfig;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.redis.test.autoconfigure.DataRedisTest;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;
import org.springframework.http.converter.StringHttpMessageConverter;
import org.springframework.http.converter.json.JacksonJsonHttpMessageConverter;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.request;

// 실행 중인 Redis가 필요하다. registry와 구독을 두 벌 만들어 인스턴스 2대를 대신한다.
@DataRedisTest
class FortuneSsePubSubTest {

    private static final long WAIT_MS = 2_000L;

    @Autowired
    private RedisConnectionFactory connectionFactory;
    @Autowired
    private StringRedisTemplate redisTemplate;

    private final ObjectMapper objectMapper = new ObjectMapper();
    private final String hash = "fortune:test-" + UUID.randomUUID();
    private final FortuneResponse response = FortuneResponse.of(
            FortuneResult.builder()
                    .color(FortuneResult.Color.builder().hex("#7A8CFF").build())
                    .music(FortuneResult.Music.builder()
                            .genres(List.of(FortuneResult.Genre.builder()
                                    .en("indie").ko("인디").moodEn("dreamy").moodKo("몽환적인")
                                    .description("설명 문장").build()))
                            .build())
                    .build(),
            "CLAUDE",
            List.of(FortuneResponse.TrackItem.builder()
                    .track("Artist - Song").videoUrl("https://www.youtube.com/watch?v=abc").videoId("abc").build()));

    private final List<RedisMessageListenerContainer> containers = new ArrayList<>();

    // 분석을 실행한 인스턴스 A, SSE가 연결된 인스턴스 B
    private Instance instanceA;
    private Instance instanceB;

    @BeforeEach
    void setUp() {
        instanceA = startInstance();
        instanceB = startInstance();
    }

    @AfterEach
    void tearDown() throws Exception {
        for (RedisMessageListenerContainer container : containers) {
            container.destroy();
        }
    }

    @Test
    @DisplayName("다른 인스턴스에 연결한 SSE가 결과를 한 번 받고, 본문이 직접 전달과 같다")
    void publishResult_reachesEmitterOnOtherInstance() throws Exception {
        MvcResult remote = openStream(instanceB);

        instanceA.publisher().publishResult(hash, response);

        assertThat(receives(remote, "event:result")).isTrue();
        assertThat(remote.getAsyncResult(WAIT_MS)).isNull();
        Thread.sleep(200); // 중복 전송이 있었다면 도착할 시간

        MvcResult direct = openStream(instanceA);
        instanceA.registry().sendResult(hash, response);

        assertThat(body(remote)).containsOnlyOnce("event:result").contains("몽환적인", "\"videoId\":\"abc\"");
        assertThat(body(remote)).isEqualTo(body(direct));
    }

    @Test
    @DisplayName("다른 인스턴스에 연결한 SSE가 오류를 받는다")
    void publishError_reachesEmitterOnOtherInstance() throws Exception {
        MvcResult remote = openStream(instanceB);

        instanceA.publisher().publishError(hash, "분석 실패");

        assertThat(receives(remote, "event:error")).isTrue();
        assertThat(body(remote)).containsOnlyOnce("event:error").contains("data:분석 실패");
    }

    @Test
    @DisplayName("발행이 실패하면 같은 인스턴스의 SSE에 직접 전달한다")
    void publish_fallsBackToLocalEmitterWhenRedisPublishFails() throws Exception {
        StringRedisTemplate failing = mock(StringRedisTemplate.class);
        when(failing.convertAndSend(anyString(), any())).thenThrow(new RuntimeException("publish 실패"));
        FortuneSsePublisher publisher = new FortuneSsePublisher(failing, objectMapper, instanceA.registry());

        MvcResult resultStream = openStream(instanceA);
        publisher.publishResult(hash, response);
        assertThat(receives(resultStream, "event:result")).isTrue();

        MvcResult errorStream = openStream(instanceA);
        publisher.publishError(hash, "분석 실패");
        assertThat(receives(errorStream, "event:error")).isTrue();
    }

    private record Instance(FortuneEmitterRegistry registry, FortuneSsePublisher publisher, MockMvc mockMvc) {}

    private Instance startInstance() {
        FortuneEmitterRegistry registry = new FortuneEmitterRegistry(redisTemplate, objectMapper);
        RedisMessageListenerContainer container = new RedisPubSubConfig().fortuneSseListenerContainer(
                connectionFactory, new FortuneSseSubscriber(registry, objectMapper));
        container.afterPropertiesSet();
        container.start();
        containers.add(container);

        MockMvc mockMvc = MockMvcBuilders
                .standaloneSetup(new FortuneController(mock(FortuneService.class), registry))
                // 독립형 MockMvc의 문자열 기본값은 UTF-8이 아니어서 운영(Spring Boot)처럼 지정한다
                .setMessageConverters(new StringHttpMessageConverter(StandardCharsets.UTF_8),
                        new JacksonJsonHttpMessageConverter())
                .build();
        return new Instance(registry, new FortuneSsePublisher(redisTemplate, objectMapper, registry), mockMvc);
    }

    private MvcResult openStream(Instance instance) throws Exception {
        return instance.mockMvc().perform(get("/api/v1/fortune/stream/{hash}", hash))
                .andExpect(request().asyncStarted())
                .andReturn();
    }

    private boolean receives(MvcResult stream, String event) throws Exception {
        long deadline = System.currentTimeMillis() + WAIT_MS;
        while (System.currentTimeMillis() < deadline) {
            if (body(stream).contains(event)) return true;
            Thread.sleep(20);
        }
        return false;
    }

    private String body(MvcResult stream) throws Exception {
        return stream.getResponse().getContentAsString(StandardCharsets.UTF_8);
    }
}
