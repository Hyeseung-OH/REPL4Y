package com.repl4y.global.config;

import lombok.Getter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.ConstructorBinding;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Getter
@ConfigurationProperties("lastfm")
public class LastFmConfig {

    private final Api api;
    private final Map<String, List<String>> koreanTagMappings;

    @ConstructorBinding
    public LastFmConfig(
            Api api,
            Map<String, List<String>> koreanTagMappings) {
        this.api = api;
        this.koreanTagMappings = immutableMappings(koreanTagMappings);
    }

    private static Map<String, List<String>> immutableMappings(
            Map<String, List<String>> mappings
    ) {
        if (mappings == null || mappings.isEmpty()) {
            return Map.of();
        }

        Map<String, List<String>> copied = new LinkedHashMap<>();

        mappings.forEach((genre, tags) -> copied.put(
                genre,
                tags == null ? List.of() : List.copyOf(tags)
        ));

        return Collections.unmodifiableMap(copied);
    }

    @Getter
    public static class Api {
        private final String key;
        private final String baseUrl;

        @ConstructorBinding
        public Api(String key, String baseUrl) {
            this.key = key;
            this.baseUrl = baseUrl;
        }
    }
}
