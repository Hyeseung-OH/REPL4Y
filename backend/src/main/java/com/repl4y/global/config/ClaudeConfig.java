package com.repl4y.global.config;

import lombok.Getter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.ConstructorBinding;

@Getter
@ConfigurationProperties("claude.api")
public class ClaudeConfig {

    private String key;
    private String model;
    private int maxTokens;
    private String baseUrl;

    @ConstructorBinding
    public ClaudeConfig(String key, String model, int maxTokens, String baseUrl) {
        this.key = key;
        this.model = model;
        this.maxTokens = maxTokens;
        this.baseUrl = baseUrl;
    }
}
