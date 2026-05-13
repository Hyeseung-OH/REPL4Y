package com.repl4y.global.config;

import lombok.Getter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.ConstructorBinding;

@Getter
@ConfigurationProperties("lastfm.api")
public class LastFmConfig {

    private final String key;
    private final String baseUrl;

    @ConstructorBinding
    public LastFmConfig(String key, String baseUrl) {
        this.key = key;
        this.baseUrl = baseUrl;
    }
}
