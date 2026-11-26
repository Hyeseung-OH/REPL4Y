package com.repl4y.domain.lastfm.service;


import org.springframework.stereotype.Component;

import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Component
public class GenreNormalizer {

    private static final Map<String, String> GENRE_ALIASES = Map.ofEntries(
            // R&B
            Map.entry("r&b", "r&b"),
            Map.entry("rnb", "r&b"),
            Map.entry("r n b", "r&b"),
            Map.entry("r-n-b", "r&b"),
            Map.entry("r and b", "r&b"),
            Map.entry("rhythm and blues", "r&b"),
            Map.entry("rhythm&blues", "r&b"),
            Map.entry("rhythm-and-blues", "r&b"),

            // Hip-hop
            Map.entry("hip-hop", "hip-hop"),
            Map.entry("hiphop", "hip-hop"),
            Map.entry("hip hop", "hip-hop"),

            // Indie
            Map.entry("indie", "indie"),

            // Pop
            Map.entry("pop", "pop"),
            Map.entry("k-pop", "pop"),
            Map.entry("kpop", "pop"),
            Map.entry("k pop", "pop")
    );

    // 표준 장르명으로 정규화
    public String normalize(String rawGenre) {
        if (rawGenre == null || rawGenre.isBlank()) {
            return "";
        }

        String normalized = Normalizer.normalize(rawGenre, Normalizer.Form.NFKC)
                .strip()
                .toLowerCase(Locale.ROOT)
                .replaceAll("[‐‑‒–—−]", "-")
                .replace('_', ' ')
                .replaceAll("\\s*&\\s*", "&")
                .replaceAll("\\s*-\\s*", "-")
                .replaceAll("\\s+", " ");

        return GENRE_ALIASES.getOrDefault(normalized, normalized);
    }

    // 전체 목록 정규화
    public List<String> normalizeAll(List<String> rawGenres) {
        if (rawGenres == null) {
            return List.of();
        }

        return rawGenres.stream()
                .map(this::normalize)
                .toList();
    }
}
