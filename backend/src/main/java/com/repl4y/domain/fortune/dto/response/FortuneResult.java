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
// Claude 응답 저장하는 DTO
// ClaudeResponse에서 파싱한 실제 풀이 데이터
public class FortuneResult {

    private Summary summary;          // 종합 요약 (핵심 기질, 현재 대운)
    private Section talents;          // 재능 분석
    private Section lifeMission;      // 인생 미션
    private Fortune10Years fortune10Years; // 향후 10년 대운 흐름
    private KeyPoints keyPoints;      // 핵심 포인트 (기회/주의)
    private ThisYear thisYear;        // 올해 운세 + 월별 흐름

    // 종합 요약: Claude가 가장 먼저 반환하는 한 줄 요약 섹션
    @Getter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Summary {
        private String title;      // 섹션 제목 (예: "당신의 사주 한 줄 요약")
        private String coreTrait;  // 핵심 기질 한 줄 요약 (예: "戊土 일간, 재물에 강한 현실주의자")
        private String daeun;      // 현재 대운 흐름 요약 (예: "甲午 대운 - 관성이 강해지는 시기")
    }

    // 범용 섹션 (재능 / 인생 미션)
    @Getter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Section {
        private String title;    // 섹션 제목
        private String content;  // 본문 내용
    }

    // 10년 대운 흐름
    @Getter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class Fortune10Years {
        private String title;          // 섹션 제목
        private String content;        // 대운 흐름 텍스트 설명
        private List<YearScore> chart; // 연도별 운세 점수 목록 (그래프 렌더링용)

        @Getter
        @Builder
        @NoArgsConstructor
        @AllArgsConstructor
        @JsonIgnoreProperties(ignoreUnknown = true)
        // 특정 연도의 운세 점수와 키워드
        public static class YearScore {
            private int year;              // 연도 (예: 2025)
            private int score;             // 운세 점수 0~100
            private List<String> keywords; // 해당 연도 핵심 키워드 (예: ["성장", "변화", "인간관계"])
        }
    }

    // 핵심 포인트: 사용자가 집중해야 할 기회와 주의사항을 각각 한 문장으로 정리한 섹션
    @Getter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class KeyPoints {
        private String title;       // 섹션 제목
        private String opportunity; // 현재 운에서 살려야 할 기회 요소
        private String caution;     // 현재 운에서 조심해야 할 위험 요소
    }

    // 올해 운세: 올해(세운) 전반적인 흐름과 월별 운세
    @Getter
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    @JsonIgnoreProperties(ignoreUnknown = true)
    public static class ThisYear {
        private String title;               // 섹션 제목
        private String content;             // 올해 전반 운세 텍스트
        private List<MonthFortune> months;  // 1월~12월 월별 운세 목록

        @Getter
        @Builder
        @NoArgsConstructor
        @AllArgsConstructor
        @JsonIgnoreProperties(ignoreUnknown = true)
        // 특정 달의 운세 레벨과 한 줄 메모
        public static class MonthFortune {
            private int month;
            private FortuneLevel level; // 운세 등급: good(좋음) / normal(보통) / caution(주의)
            private String note;        // 해당 달 한 줄 메모 (예: "계약·결정은 다음 달로 미룰 것")
            private int score;      // 해당 달 운세 점수

            // 월별 운세 등급
            public enum FortuneLevel {
                good, normal, caution, bad
            }
        }
    }
}
