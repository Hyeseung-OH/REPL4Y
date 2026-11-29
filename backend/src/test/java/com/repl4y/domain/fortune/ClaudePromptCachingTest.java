package com.repl4y.domain.fortune;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.repl4y.domain.fortune.client.ClaudeClient;
import com.repl4y.domain.fortune.dto.request.FortuneRequest;
import com.repl4y.domain.fortune.prompt.PromptBuilder;
import com.repl4y.global.config.AppConfig;
import com.repl4y.global.config.ClaudeConfig;
import com.repl4y.global.config.LastFmConfig;
import com.repl4y.global.config.YoutubeConfig;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.util.ReflectionTestUtils;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

// 실제 Claude API를 2번 호출한다(비용 발생). 토큰 사용량은 ClaudeClient 로그로 남는다.
@Tag("external-api")
@SpringBootTest(
        classes = {AppConfig.class, ClaudeClient.class, PromptBuilder.class},
        webEnvironment = SpringBootTest.WebEnvironment.NONE)
@EnableConfigurationProperties({ClaudeConfig.class, LastFmConfig.class, YoutubeConfig.class})
class ClaudePromptCachingTest {

    @Autowired ClaudeClient claudeClient;
    @Autowired PromptBuilder promptBuilder;
    @Autowired ObjectMapper objectMapper;

    @Test
    @DisplayName("시스템 프롬프트가 같은 연속 2회 호출의 토큰 사용량")
    void logsTokenUsageOfTwoConsecutiveCalls() {
        FortuneIntegrationTest sample = new FortuneIntegrationTest();
        sample.objectMapper = objectMapper;

        for (String birthDate : List.of("2001-01-20", "1999-07-15")) {
            FortuneRequest request = ReflectionTestUtils.invokeMethod(sample, "buildTestRequest");
            ReflectionTestUtils.setField(request.getUser(), "birthDate", birthDate);

            assertThat(claudeClient.call(
                    promptBuilder.getSystemPrompt(),
                    promptBuilder.buildUserPrompt(request))).isNotNull();
        }
    }
}
