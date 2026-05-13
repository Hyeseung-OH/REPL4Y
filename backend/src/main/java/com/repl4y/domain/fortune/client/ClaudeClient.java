package com.repl4y.domain.fortune.client;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.repl4y.domain.fortune.client.dto.request.ClaudeRequest;
import com.repl4y.domain.fortune.client.dto.response.ClaudeResponse;
import com.repl4y.domain.fortune.dto.response.FortuneResult;
import com.repl4y.global.config.ClaudeConfig;
import com.repl4y.global.exception.BusinessException;
import com.repl4y.global.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
// Claude API HTTP 호출을 담당하는 클라이언트
public class ClaudeClient {

    private final RestClient claudeRestClient;  // ClaudeConfig에서 등록한 빈
    private final ClaudeConfig claudeConfig;
    private final ObjectMapper objectMapper;    // Spring Boot 자동 등록 빈

    private static final String MESSAGES_PATH = "/v1/messages";

    // Claude API를 호출하여 FortuneResult를 반환
    public FortuneResult call(String systemPrompt, String userPrompt) {
        ClaudeRequest request = buildRequest(systemPrompt, userPrompt);

        log.info("Claude API 호출 시작. model={}", claudeConfig.getModel());
        long start = System.currentTimeMillis();

        try {
            ClaudeResponse response = claudeRestClient.post()
                    .uri(MESSAGES_PATH)
                    .body(request)
                    .retrieve()
                    .body(ClaudeResponse.class);

            long elapsed = System.currentTimeMillis() - start;
            log.info("Claude API 호출 완료. elapsed={}ms", elapsed);

            return parseResponse(response);
        } catch (RestClientException e) {
            log.error("Claude API 호출 실패. {}", e.getMessage(), e);
            throw new BusinessException(ErrorCode.CLAUDE_API_ERROR);
        }
    }

    // Claude API 요청 DTO 조립
    private ClaudeRequest buildRequest(String systemPrompt, String userPrompt) {
        return ClaudeRequest.builder()
                .model(claudeConfig.getModel())
                .maxTokens(claudeConfig.getMaxTokens())
                .system(List.of(
                        ClaudeRequest.SystemBlock.builder()
                                .type("text")
                                .text(systemPrompt)
                                .cacheControl(ClaudeRequest.SystemBlock.CacheControl.builder()
                                        .type("ephemeral")
                                        .build())
                                .build()
                ))
                .messages(List.of(
                        ClaudeRequest.Message.builder()
                                .role("user")
                                .content(userPrompt)
                                .build()
                ))
                .build();
    }

    // Claude 응답을 FortuneResult로 파싱
    private FortuneResult parseResponse(ClaudeResponse response) {
        if (response == null) {
            log.error("Claude API 응답이 null입니다.");
            throw new BusinessException(ErrorCode.INTERNAL_ERROR);
        }

        // 토큰 사용량 로깅 — 비용 모니터링 및 Prompt Caching 동작 확인용
        if (response.getUsage() != null) {
            ClaudeResponse.Usage usage = response.getUsage();
            log.info("Claude 토큰 사용량. input={}, output={}, cacheRead={}, cacheCreate={}",
                    usage.getInputTokens(),
                    usage.getOutputTokens(),
                    usage.getCacheReadInputTokens(),
                    usage.getCacheCreationInputTokens()
            );
        }

        // 응답이 잘린 경우
        if ("max_tokens".equals(response.getStopReason())) {
            log.error("Claude 응답이 max_tokens로 잘렸습니다. max-tokens 값을 늘려야 합니다.");
            throw new BusinessException(ErrorCode.CLAUDE_TOKEN_LIMIT);
        }

        String responseText = response.extractText();
        log.debug("Claude 원본 응답: {}", responseText);

        String cleanedText = responseText
                .replaceAll("(?s)```json\\s*", "")  // ```json 제거
                .replaceAll("(?s)```\\s*", "")       // ``` 제거
                .trim();

        try {
            return objectMapper.readValue(cleanedText, FortuneResult.class);
        } catch (JsonProcessingException e) {
            log.error("Claude 응답 JSON 파싱 실패. response={}", cleanedText, e);
            throw new BusinessException(ErrorCode.CLAUDE_PARSE_ERROR);
        }
    }
}
