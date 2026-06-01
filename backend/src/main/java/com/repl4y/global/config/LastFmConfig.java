package com.repl4y.global.config;

import lombok.Getter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.ConstructorBinding;

import java.util.List;

@Getter
@ConfigurationProperties("lastfm")
public class LastFmConfig {

    private final Api api;
    private final List<String> kPrefixTags;

    @ConstructorBinding
    public LastFmConfig(Api api, List<String> kPrefixTags) {
        this.api = api;
        this.kPrefixTags = kPrefixTags != null ? kPrefixTags : List.of();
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
