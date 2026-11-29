package com.repl4y.domain.fortune.controller;

import com.repl4y.domain.fortune.dto.request.FortuneRequest;
import com.repl4y.domain.fortune.dto.response.FortuneResponse;
import com.repl4y.domain.fortune.service.FortuneService;
import com.repl4y.domain.fortune.sse.FortuneEmitterRegistry;
import com.repl4y.global.response.ApiResponse;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.context.request.async.AsyncRequestTimeoutException;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

import java.nio.charset.StandardCharsets;

@Slf4j
@RestController
@RequestMapping("/api/v1/fortune")
@RequiredArgsConstructor
public class FortuneController {

    private final FortuneService fortuneService;
    private final FortuneEmitterRegistry emitterRegistry;

    @PostMapping("/analyze")
    public ResponseEntity<ApiResponse<FortuneResponse>> getFortune(
            @Valid @RequestBody FortuneRequest request
            ) {

        FortuneResponse response = fortuneService.startAnalysis(request);
        return ResponseEntity.ok(ApiResponse.success(response));
    }

    // SSE 연결 엔드포인트
    @GetMapping(value = "/stream/{hash}", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@PathVariable String hash) {
        log.info("SSE 연결. hash={}", hash);
        return emitterRegistry.register(hash);
    }

    // SSE 타임아웃. 여기서 처리하지 않으면 전역 처리의 500 JSON이 되어 클라이언트가 error 이벤트를 받지 못한다.
    @ExceptionHandler(AsyncRequestTimeoutException.class)
    public ResponseEntity<String> handleStreamTimeout() {
        return ResponseEntity.ok()
                .contentType(new MediaType(MediaType.TEXT_EVENT_STREAM, StandardCharsets.UTF_8))
                .body("event:error\ndata:분석 시간이 초과되었습니다. 다시 시도해 주세요.\n\n");
    }
}
