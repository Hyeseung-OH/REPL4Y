package com.repl4y.global.config;

import lombok.Getter;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.ConstructorBinding;

@Getter
@ConfigurationProperties("youtube.api")
public class YoutubeConfig {

    private final String key;
    private final String baseUrl;

    @ConstructorBinding
    public YoutubeConfig(String key, String baseUrl) {
        this.key = key;
        this.baseUrl = baseUrl;
    }
}
