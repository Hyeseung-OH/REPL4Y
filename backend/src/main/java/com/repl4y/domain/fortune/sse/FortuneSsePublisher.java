package com.repl4y.domain.fortune.sse;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.repl4y.domain.fortune.dto.response.FortuneResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
// 분석 완료/실패를 Redis 채널에 발행한다. SSE가 어느 인스턴스에 연결돼 있는지 알 수 없어 모든 인스턴스에 알린다.
public class FortuneSsePublisher {

    public static final String CHANNEL = "fortune:sse";

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final FortuneEmitterRegistry emitterRegistry;

    // result가 있으면 완료, 없으면 실패
    public record SseMessage(String hash, FortuneResponse result, String error) {}

    public void publishResult(String hash, FortuneResponse result) {
        try {
            publish(new SseMessage(hash, result, null));
        } catch (Exception e) {
            log.warn("SSE 결과 발행 실패. 이 인스턴스에서 직접 전달. hash={}", hash, e);
            emitterRegistry.sendResult(hash, result);
        }
    }

    public void publishError(String hash, String message) {
        try {
            publish(new SseMessage(hash, null, message));
        } catch (Exception e) {
            log.warn("SSE 오류 발행 실패. 이 인스턴스에서 직접 전달. hash={}", hash, e);
            emitterRegistry.sendError(hash, message);
        }
    }

    private void publish(SseMessage message) throws Exception {
        redisTemplate.convertAndSend(CHANNEL, objectMapper.writeValueAsString(message));
    }
}
