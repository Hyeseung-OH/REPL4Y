package com.repl4y.domain.fortune.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Getter
@Builder
@NoArgsConstructor
@AllArgsConstructor
// API 최종 응답 DTO
// 백엔드 → 프론트 응답
public class FortuneResponse {

    private FortuneResult result;
    private String cacheSource;
    private String hash;

    public static FortuneResponse of(FortuneResult result, String cacheSource) {
        return FortuneResponse.builder()
                .result(result)
                .cacheSource(cacheSource)
                .build();
    }

    // PENDING 상태일 때
    public static FortuneResponse pending(String hash) {
        return FortuneResponse.builder()
                .cacheSource("PENDING")
                .hash(hash)
                .result(null)
                .build();
    }
}
