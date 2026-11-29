package com.repl4y.domain.lastfm.service;

import com.repl4y.global.config.LastFmConfig;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(OutputCaptureExtension.class)
class GenreTagResolverTest {

    private final GenreNormalizer genreNormalizer =
            new GenreNormalizer();

    private final LastFmConfig lastFmConfig =
            new LastFmConfig(
                    null,
                    Map.of(
                            "r&b", List.of(
                                    "krnb",
                                    "korean rnb"
                            ),
                            "hip-hop", List.of(
                                    "khiphop",
                                    "korean rap",
                                    "korean hip-hop"
                            ),
                            "indie", List.of(
                                    "korean indie",
                                    "k-indie"
                            ),
                            "pop", List.of(
                                    "k-pop"
                            )
                    )
            );

    private final GenreTagResolver genreTagResolver =
            new GenreTagResolver(
                    genreNormalizer,
                    lastFmConfig
            );

    @Test
    @DisplayName("R&B는 한국 태그와 일반 장르 및 mood 순서로 변환한다")
    void resolve_rnbFallbackTags() {
        assertThat(
                genreTagResolver.resolve(
                        "RNB",
                        "Dreamy"
                )
        ).containsExactly(
                "krnb",
                "korean rnb",
                "r&b",
                "dreamy"
        );
    }

    @Test
    @DisplayName("Hip-hop은 설정된 한국 태그 순서를 유지한다")
    void resolve_hipHopFallbackTags() {
        assertThat(
                genreTagResolver.resolve(
                        "Hip Hop",
                        "Energetic"
                )
        ).containsExactly(
                "khiphop",
                "korean rap",
                "korean hip-hop",
                "hip-hop",
                "energetic"
        );
    }

    @Test
    @DisplayName("한국 매핑이 없는 장르는 원래 장르 다음에 mood를 사용한다")
    void resolve_unmappedGenreUsesGenreThenMood() {
        assertThat(
                genreTagResolver.resolve(
                        "Dream Pop",
                        "Atmospheric"
                )
        ).containsExactly(
                "dream pop",
                "atmospheric"
        );
    }

    @Test
    @DisplayName("장르와 mood가 같으면 중복 태그를 제거한다")
    void resolve_removesDuplicateMoodTag() {
        assertThat(
                genreTagResolver.resolve(
                        "Indie",
                        "indie"
                )
        ).containsExactly(
                "korean indie",
                "k-indie",
                "indie"
        );
    }

    @Test
    @DisplayName("장르가 없어도 mood가 있으면 mood 태그를 반환한다")
    void resolve_usesMoodWhenGenreIsMissing() {
        assertThat(
                genreTagResolver.resolve(
                        null,
                        "Melancholic"
                )
        ).containsExactly(
                "melancholic"
        );
    }

    @Test
    @DisplayName("장르와 mood가 모두 없으면 빈 태그 목록을 반환한다")
    void resolve_returnsEmptyListWhenAllInputsAreBlank() {
        assertThat(
                genreTagResolver.resolve(
                        null,
                        null
                )
        ).isEmpty();

        assertThat(
                genreTagResolver.resolve(
                        "   ",
                        "   "
                )
        ).isEmpty();
    }

    @Test
    @DisplayName("기존 단일 인자 호출은 mood 없이 장르 fallback 태그를 반환한다")
    void resolve_singleArgumentMaintainsCompatibility() {
        assertThat(
                genreTagResolver.resolve("Pop")
        ).containsExactly(
                "k-pop",
                "pop"
        );
    }

    @ParameterizedTest
    @CsvSource({
            "dreamy, dreamy",
            "feel-good, feel-good",
            "'  Dreamy  ', dreamy",
            "dreamy_pop, dreamy pop",
            "'late    night', late night",
            "late night drive, late night drive",
            "aaaaaaaaaa aaaaaaaaaa aaaaaaaa, aaaaaaaaaa aaaaaaaaaa aaaaaaaa"
    })
    @DisplayName("형식에 맞는 mood는 정규화해서 태그로 사용한다")
    void resolve_keepsValidMood(String rawMood, String expected) {
        assertThat(
                genreTagResolver.resolve("Dream Pop", rawMood)
        ).containsExactly(
                "dream pop",
                expected
        );
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "몽환적",
            "chill!",
            "chill/dreamy",
            "80s",
            "very late night drive",
            "late-night-drive-vibes",
            "aaaaaaaaaa aaaaaaaaaa aaaaaaaaa"
    })
    @DisplayName("형식에 맞지 않는 mood는 태그에서 제외한다")
    void resolve_excludesInvalidMood(String rawMood) {
        assertThat(
                genreTagResolver.resolve("Dream Pop", rawMood)
        ).containsExactly(
                "dream pop"
        );
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = "   ")
    @DisplayName("mood가 null이거나 비어 있으면 경고 없이 장르 태그만 반환한다")
    void resolve_ignoresBlankMoodWithoutWarning(String rawMood, CapturedOutput output) {
        assertThat(
                genreTagResolver.resolve("Dream Pop", rawMood)
        ).containsExactly(
                "dream pop"
        );

        assertThat(output).doesNotContain("moodEn 형식 검증 실패");
    }

    @Test
    @DisplayName("형식 검증에 실패하면 원본 값을 경고 로그에 남긴다")
    void resolve_logsRawValueOfInvalidMood(CapturedOutput output) {
        genreTagResolver.resolve("Dream Pop", "Chill_Vibes!");

        assertThat(output).contains("moodEn 형식 검증 실패. moodEn=Chill_Vibes!");
    }
}