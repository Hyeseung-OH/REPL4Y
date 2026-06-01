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
    private String track;     // "아티스트 - 곡제목"
    private String videoUrl;  // YouTube URL
    private String videoId; // YouTube video ID

    public static FortuneResponse of(FortuneResult result, String cacheSource, String track, String videoUrl, String videoId) {
        return FortuneResponse.builder()
                .result(result)
                .cacheSource(cacheSource)
                .track(track)
                .videoUrl(videoUrl)
                .videoId(videoId)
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
