package com.repl4y.domain.lastfm.service;

import org.junit.jupiter.api.Test;

import org.junit.jupiter.api.Test;
import java.util.List;
import static org.assertj.core.api.Assertions.assertThat;

public class GenreNormalizerTest {

    private final GenreNormalizer genreNormalizer = new GenreNormalizer();

    @Test
    void normalize_rnbAliases() {
        assertThat(genreNormalizer.normalize("R&B")).isEqualTo("r&b");
        assertThat(genreNormalizer.normalize("rnb")).isEqualTo("r&b");
        assertThat(genreNormalizer.normalize("R & B")).isEqualTo("r&b");
        assertThat(genreNormalizer.normalize("R and B")).isEqualTo("r&b");
        assertThat(genreNormalizer.normalize("Rhythm and Blues")).isEqualTo("r&b");
    }

    @Test
    void normalize_hipHopAliases() {
        assertThat(genreNormalizer.normalize("Hip-Hop")).isEqualTo("hip-hop");
        assertThat(genreNormalizer.normalize("hip hop")).isEqualTo("hip-hop");
        assertThat(genreNormalizer.normalize("HIPHOP")).isEqualTo("hip-hop");
        assertThat(genreNormalizer.normalize("hip_ hop")).isEqualTo("hip-hop");
    }

    @Test
    void normalize_kPopAliases() {
        assertThat(genreNormalizer.normalize("Pop")).isEqualTo("pop");
        assertThat(genreNormalizer.normalize("K-Pop")).isEqualTo("pop");
        assertThat(genreNormalizer.normalize("kpop")).isEqualTo("pop");
        assertThat(genreNormalizer.normalize("K Pop")).isEqualTo("pop");
    }

    @Test
    void normalize_preservesUnknownSubgenre() {
        assertThat(genreNormalizer.normalize("Dream Pop"))
                .isEqualTo("dream pop");

        assertThat(genreNormalizer.normalize("Neo Soul"))
                .isEqualTo("neo soul");

        assertThat(genreNormalizer.normalize("Alternative R&B"))
                .isEqualTo("alternative r&b");
    }

    @Test
    void normalize_handlesWhitespaceAndUnicodeDash() {
        assertThat(genreNormalizer.normalize("  HIP – HOP  "))
                .isEqualTo("hip-hop");
    }

    @Test
    void normalize_handlesNullAndBlank() {
        assertThat(genreNormalizer.normalize(null)).isEmpty();
        assertThat(genreNormalizer.normalize("")).isEmpty();
        assertThat(genreNormalizer.normalize("   ")).isEmpty();
    }

    @Test
    void normalizeAll_preservesOrderAndSize() {
        List<String> result = genreNormalizer.normalizeAll(
                List.of("RNB", "Hip Hop", "Dream Pop")
        );

        assertThat(result).containsExactly(
                "r&b",
                "hip-hop",
                "dream pop"
        );
    }

    @Test
    void normalizeAll_returnsEmptyListForNull() {
        assertThat(genreNormalizer.normalizeAll(null)).isEmpty();
    }
}
