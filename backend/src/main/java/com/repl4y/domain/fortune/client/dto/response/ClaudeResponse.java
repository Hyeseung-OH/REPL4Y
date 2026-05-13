package com.repl4y.domain.fortune.client.dto.response;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.List;

@Getter
@NoArgsConstructor
@JsonIgnoreProperties(ignoreUnknown = true) // 매핑되지 않은 필드가 있어도 예외를 던지지 않음
// Claude API 응답 바디를 역질렬화하는 DTO
// Claude API → 백엔드 응답
public class ClaudeResponse {

    private List<ContentBlock> content;

    @JsonProperty("stop_reason")
    private String stopReason;      // 요청 종료 이유 - end_trun 정상 완료, max_tokens 토큰 초과

    private Usage usage;        // 토큰 사용량

    public String extractText() {       // 응답 텍스트를 꺼내는 편의 메서드
        if (content == null || content.isEmpty()) {
            return "";
        }
        return content.stream()
                .filter(block -> "text".equals(block.getType()))
                .map(ContentBlock::getText)
                .findFirst()
                .orElse("");
    }

    @Getter
    @NoArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class ContentBlock {

        private String type;
        private String text;
    }

    @Getter
    @NoArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Usage {

        @JsonProperty("input_tokens")
        private int inputTokens;        // 입력 토큰 수

        @JsonProperty("output_tokens")
        private int outputTokens;       // 출력 토큰 수

        @JsonProperty("cache_read_input_tokens")
        private int cacheReadInputTokens;       // 캐시에서 읽은 입력 토큰 수, 이 값이 0보다 크면 캐싱이 동작 중

        @JsonProperty("cache_creation_input_tokens")
        private int cacheCreationInputTokens;       // 캐시에 새로 쓴 입력 토큰 수, 처음 요청 시 시스템 프롬프트가 캐시에 저장될 때 쓰이는 값
    }
}