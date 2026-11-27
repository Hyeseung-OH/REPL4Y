package com.repl4y.domain.fortune.sse;

import com.repl4y.domain.fortune.dto.response.FortuneResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Component
@RequiredArgsConstructor
public class FortuneEmitterRegistry {

    // 클로드 최대 응답 시간 넉넉히 130초
    private static final long SSE_TIMEOUT_MS = 130_000L;

    private final ConcurrentHashMap<String, SseEmitter> emitters = new ConcurrentHashMap<>();
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    public SseEmitter register(String hash) {
        // 1. emitter를 먼저 등록한다. 아래 조회 중에 분석이 끝나도 sendResult가 이 emitter를 찾는다.
        SseEmitter emitter = new SseEmitter(SSE_TIMEOUT_MS);

        SseEmitter previous = emitters.put(hash, emitter);
        if (previous != null) {
            log.debug("기존 Emitter 교체. hash={}", hash);
            try { previous.complete(); } catch (Exception ignored) {}
        }

        emitter.onCompletion(() -> emitters.remove(hash, emitter));
        emitter.onTimeout(() -> {
            log.warn("SSE 타임아웃. hash={}", hash);
            emitters.remove(hash, emitter);
        });
        emitter.onError(e -> {
            log.warn("SSE 에러. hash={}", hash, e);
            emitters.remove(hash, emitter);
        });

        // 2. 이미 완료됐으면 바로 전달한다. 컨트롤러 반환 전의 send는 버퍼에 담겼다가 응답이 열릴 때 전송된다.
        try {
            String cachedJson = redisTemplate.opsForValue().get(hash);
            if (cachedJson != null) {
                FortuneResponse result = objectMapper.readValue(cachedJson, FortuneResponse.class);
                // map에서 먼저 꺼낸 쪽만 보낸다 (sendResult와의 중복 전송 방지)
                if (emitters.remove(hash, emitter)) {
                    log.info("SSE 연결 시점에 이미 분석 완료. 즉시 push. hash={}", hash);
                    sendAndComplete(hash, emitter, result);
                }
            }
        } catch (Exception e) {
            log.warn("SSE 등록 시 Redis 조회 실패. 대기 상태 유지. hash={}", hash, e);
        }

        return emitter;
    }

    public void sendResult(String hash, Object result) {
        SseEmitter emitter = emitters.remove(hash);
        if (emitter == null) {
            log.debug("Emitter 없음 — 재연결 전 완료. hash={}", hash);
            return;
        }
        sendAndComplete(hash, emitter, result);
    }

    private void sendAndComplete(String hash, SseEmitter emitter, Object result) {
        try {
            emitter.send(SseEmitter.event().name("result").data(result));
            emitter.complete();
        } catch (Exception e) {
            log.warn("SSE 전송 실패. hash={}", hash, e);
            emitter.completeWithError(e);
        }
    }

    public void sendError(String hash, String message) {
        SseEmitter emitter = emitters.get(hash);
        if (emitter == null) return;
        try {
            emitter.send(SseEmitter.event().name("error").data(message));
            emitter.complete();
        } catch (Exception e) {
            emitter.completeWithError(e);
        }
    }
}
