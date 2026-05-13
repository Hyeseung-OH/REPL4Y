package com.repl4y.domain.fortune.client.dto.request;

import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.Builder;
import lombok.Getter;

import java.util.List;

@Getter
@Builder
// Claude API에 전송할 요청 DTO
// 백엔드 → Claude API 요청
public class ClaudeRequest {

    private String model;       // 사용할 모델
    @JsonProperty("max_tokens")
    private int maxTokens;       // 생성할 최대 토큰 수
    private List<SystemBlock> system; // 시스템 프롬프트
    private List<Message> messages;      // 대화 메시지 목록

    @Getter
    @Builder
    // Claude API 메시지 단위
    public static class Message {
        private String role;
        private String content;
    }

    // 프롬프트 캐싱
    @Getter
    @Builder
    public static class SystemBlock {
        private String type;
        private String text;
        @JsonProperty("cache_control")
        private CacheControl cacheControl;

        @Getter
        @Builder
        public static class CacheControl {
            private String type; // "ephemeral"
        }
    }
}
