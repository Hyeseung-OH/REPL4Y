package com.repl4y.domain.fortune.sse;

import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.util.concurrent.ConcurrentHashMap;

@Slf4j
@Component
public class FortuneEmitterRegistry {

    // 클로드 최대 응답 시간 넉넉히 130초
    private static final long SSE_TIMEOUT_MS = 130_000L;

    private final ConcurrentHashMap<String, SseEmitter> emitters = new ConcurrentHashMap<>();

    public SseEmitter register(String hash) {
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

        return emitter;
    }

    // 분석 완료 시 결과 push, emitter가 없으면 스킵
    public void sendResult(String hash, Object result) {
        SseEmitter emitter = emitters.get(hash);

        if (emitter == null) {
            log.debug("Emitter 없음 — 재연결 전 완료. hash={}", hash);
            return;
        }
        try {
            emitter.send(SseEmitter.event().name("result").data(result));
            emitter.complete();
        } catch (Exception e) {
            log.warn("SSE 전송 실패. hash={}", hash, e);
            emitter.completeWithError(e);
        }
    }

    // 분석 도중 에러 발생 시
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
