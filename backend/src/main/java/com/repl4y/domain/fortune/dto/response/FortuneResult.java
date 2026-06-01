package com.repl4y.domain.fortune.dto.response;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.util.List;

@Getter
@Builder
@NoArgsConstructor // 기본 생성자 자동 생성
@AllArgsConstructor // 전체 필드를 인자로 받는 생성자 자동 생성
@JsonIgnoreProperties(ignoreUnknown = true)
// Claude 응답 저장하는 DTO
// ClaudeResponse에서 파싱한 실제 풀이 데이터
public class FortuneResult {

    private Color color;
    private Place place;
    private Music music;

    @Getter @Builder @NoArgsConstructor @AllArgsConstructor @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Color {
        private String hex;
        private String name;
        private String description;
    }

    @Getter @Builder @NoArgsConstructor @AllArgsConstructor @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Place {
        private String name;
        private String description;
    }

    @Getter @Builder @NoArgsConstructor @AllArgsConstructor @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Music {
        private List<Genre> genres;
        private List<String> moodEn;
        private List<String> moodKo;
        private String energyKo;
    }

    @Getter @Builder @NoArgsConstructor @AllArgsConstructor @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Genre {
        private String en;
        private String ko;
        private String description;
    }
}
