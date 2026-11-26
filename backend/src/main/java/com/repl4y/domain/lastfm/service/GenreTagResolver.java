package com.repl4y.domain.lastfm.service;

import com.repl4y.global.config.LastFmConfig;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import static org.springframework.util.StringUtils.hasText;

@Component
@RequiredArgsConstructor
public class GenreTagResolver {

    private final GenreNormalizer genreNormalizer;
    private final LastFmConfig lastFmConfig;

    public List<String> resolve(String rawGenre) {
        return resolve(rawGenre, null);
    }

    // 장르에 사용할 Last.fm 태그를 우선순위 순서로 반환
    public List<String> resolve(String rawGenre, String rawMood) {
        String genre = genreNormalizer.normalize(rawGenre);
        String mood = normalizeMood(rawMood);

        Set<String> tags = new LinkedHashSet<>();

        if (!genre.isBlank()) {
            List<String> koreanTags = lastFmConfig
                    .getKoreanTagMappings()
                    .getOrDefault(genre, List.of());

            koreanTags.stream()
                    .filter(this::hasText)
                    .map(String::strip)
                    .forEach(tags::add);

            tags.add(genre);
        }

        if (!mood.isBlank()) tags.add(mood);

        return List.copyOf(tags);
    }

    private String normalizeMood(String rawMood) {
        if (!hasText(rawMood)) return "";

        return rawMood.strip()
                .toLowerCase(Locale.ROOT)
                .replace('_', ' ')
                .replaceAll("\\s+", " ");
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
