package com.repl4y.domain.fortune.sse;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.connection.MessageListener;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
// 발행된 메시지를 받아 이 인스턴스에 연결된 emitter가 있으면 전달한다.
public class FortuneSseSubscriber implements MessageListener {

    private final FortuneEmitterRegistry emitterRegistry;
    private final ObjectMapper objectMapper;

    @Override
    public void onMessage(Message message, byte[] pattern) {
        try {
            FortuneSsePublisher.SseMessage sseMessage =
                    objectMapper.readValue(message.getBody(), FortuneSsePublisher.SseMessage.class);

            if (sseMessage.result() != null) {
                emitterRegistry.sendResult(sseMessage.hash(), sseMessage.result());
            } else {
                emitterRegistry.sendError(sseMessage.hash(), sseMessage.error());
            }
        } catch (Exception e) {
            log.warn("SSE 메시지 처리 실패.", e);
        }
    }
}
