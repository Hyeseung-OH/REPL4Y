package com.repl4y.domain.fortune.sse;

import com.repl4y.domain.fortune.dto.response.FortuneResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import com.fasterxml.jackson.databind.ObjectMapper;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executor;

@Slf4j
@Component
@RequiredArgsConstructor
public class FortuneEmitterRegistry {

    // 클로드 최대 응답 시간 넉넉히 130초
    private static final long SSE_TIMEOUT_MS = 130_000L;

    @Qualifier("fortuneTaskExecutor")
    private final Executor fortuneTaskExecutor;

    private final ConcurrentHashMap<String, SseEmitter> emitters = new ConcurrentHashMap<>();
    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;

    public SseEmitter register(String hash) {
        // 1. 분석이 이미 완료됐는지 Redis에서 먼저 확인
        try {
            String cachedJson = redisTemplate.opsForValue().get(hash);
            if (cachedJson != null) {
                log.info("SSE 연결 시점에 이미 분석 완료. 즉시 push. hash={}", hash);
                SseEmitter immediateEmitter = new SseEmitter(SSE_TIMEOUT_MS);
                FortuneResponse result = objectMapper.readValue(cachedJson, FortuneResponse.class);
                immediateEmitter.onCompletion(() -> {});
                CompletableFuture.runAsync(() -> {
                    try {
                        immediateEmitter.send(SseEmitter.event().name("result").data(result));
                        immediateEmitter.complete();
                    } catch (Exception e) {
                        log.warn("즉시 push 실패. hash={}", hash, e);
                        immediateEmitter.completeWithError(e);
                    }
                }, fortuneTaskExecutor);
                return immediateEmitter;
            }
        } catch (Exception e) {
            log.warn("SSE 등록 시 Redis 조회 실패. 일반 등록으로 진행. hash={}", hash, e);
        }

        // 2. 아직 분석 중이면 emitter 등록 후 대기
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
