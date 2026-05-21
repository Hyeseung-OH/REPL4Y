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

    private Persona persona;
    private String pattern; // 공통 패턴
    private Music music;

    @Getter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Persona {
        private PersonaCard core;
        private PersonaCard social;
        private PersonaCard love;
    }

    @Getter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class PersonaCard {
        private String label; // 본캐, 사회캐, 연애캐
        private String title; // 유형명
        private String oneLiner; // 해당 캐릭터 한 줄 요약
        private String description; // 상세 분석
    }

    @Getter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Music {
        private List<String> moodEn;    // Last.fm 검색용, 적합도 순 3개 (예: ["melancholic", "dreamy", "sad"])
        private List<String> moodKo;          // 프론트 표시용 (예: "몽환적")
        private List<String> genreEn;   // Last.fm 검색용, 적합도 순 3개 (예: ["indie", "alternative", "folk"])
        private List<String> genreKo;         // 프론트 표시용 (예: "인디")
        private String energyKo;        // 프론트 표시용 (예: "저에너지")
        private String backgroundColor; // 프론트 표시용 컬러
    }
}
