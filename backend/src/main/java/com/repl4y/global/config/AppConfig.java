package com.repl4y.global.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import org.apache.hc.client5.http.config.RequestConfig;
import org.apache.hc.client5.http.impl.classic.HttpClients;
import org.apache.hc.core5.util.Timeout;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.HttpComponentsClientHttpRequestFactory;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.web.client.RestClient;

import java.util.concurrent.Executor;

@Configuration
@RequiredArgsConstructor
public class AppConfig {

    private final ClaudeConfig claudeConfig;

    // Claude API 호출 전용 RestClient
    @Bean
    public RestClient claudeRestClient() {
        RequestConfig requestConfig = RequestConfig.custom()
                .setConnectTimeout(Timeout.ofSeconds(5))
                .setResponseTimeout(Timeout.ofSeconds(120))  // Claude 최대 응답 대기
                .build();

        var httpClient = HttpClients.custom()
                .setDefaultRequestConfig(requestConfig)
                .build();

        HttpComponentsClientHttpRequestFactory factory =
                new HttpComponentsClientHttpRequestFactory(httpClient);

        return RestClient.builder()
                .requestFactory(factory)
                .baseUrl(claudeConfig.getBaseUrl())
                // Claude API 인증 헤더: 모든 요청에 공통 적용
                .defaultHeader("x-api-key", claudeConfig.getKey())
                // 요청/응답 타입 지정
                .defaultHeader("Content-Type", "application/json")
                .defaultHeader("Accept", "application/json")
                // Anthropic API 버전
                .defaultHeader("anthropic-version", "2023-06-01")
                .defaultHeader("anthropic-beta", "prompt-caching-2024-07-31")
                .build();
    }

    @Bean
    public ObjectMapper objectMapper() {
        return new ObjectMapper();
    }

    // Claude API 비동기 호출 전용 스레드풀
    // 동시 분석 요청 최대 10개, 큐 20개
    @Bean(name = "fortuneTaskExecutor")
    public Executor fortuneTaskExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();

        executor.setCorePoolSize(5);
        executor.setMaxPoolSize(10);
        executor.setQueueCapacity(20);
        executor.setThreadNamePrefix("fortune-async-");
        executor.initialize();

        return executor;
    }
}
