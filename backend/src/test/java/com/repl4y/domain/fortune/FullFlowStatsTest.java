package com.repl4y.domain.fortune;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.repl4y.domain.fortune.client.ClaudeClient;
import com.repl4y.domain.fortune.dto.request.FortuneRequest;
import com.repl4y.domain.fortune.dto.response.FortuneResponse;
import com.repl4y.domain.fortune.dto.response.FortuneResult;
import com.repl4y.domain.fortune.prompt.PromptBuilder;
import com.repl4y.domain.fortune.service.MusicRecommendationService;
import com.repl4y.domain.lastfm.client.LastFmClient;
import com.repl4y.domain.lastfm.service.GenreNormalizer;
import com.repl4y.domain.lastfm.service.GenreTagResolver;
import com.repl4y.domain.lastfm.service.LastFmService;
import com.repl4y.domain.youtube.client.YouTubeClient;
import com.repl4y.domain.youtube.service.YouTubeService;
import com.repl4y.global.config.AppConfig;
import com.repl4y.global.config.ClaudeConfig;
import com.repl4y.global.config.LastFmConfig;
import com.repl4y.global.config.YoutubeConfig;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;

// 실제 Claude, Last.fm, YouTube를 호출한다(비용·쿼터 발생). 입력마다 Claude → 음악 추천을 실행하고 결과를 저장한다.
// RecommendationStats는 MusicRecommendationService의 "음악 추천 요약" 로그로 남는다.
@Tag("external-api")
@EnabledIfEnvironmentVariable(named = "FULL_FLOW_DIR", matches = ".+")
@ExtendWith(OutputCaptureExtension.class)
@SpringBootTest(
        classes = {AppConfig.class, ClaudeClient.class, PromptBuilder.class,
                LastFmClient.class, LastFmService.class, GenreTagResolver.class, GenreNormalizer.class,
                YouTubeClient.class, YouTubeService.class, MusicRecommendationService.class},
        webEnvironment = SpringBootTest.WebEnvironment.NONE)
@EnableConfigurationProperties({ClaudeConfig.class, LastFmConfig.class, YoutubeConfig.class})
class FullFlowStatsTest {

    private static final int MAX_INPUTS = 10;   // YouTube 최대 90회 = 9,000 unit

    @Autowired ClaudeClient claudeClient;
    @Autowired PromptBuilder promptBuilder;
    @Autowired MusicRecommendationService musicRecommendationService;
    @Autowired ObjectMapper objectMapper;
    @MockitoSpyBean YouTubeClient youTubeClient;

    @Test
    void measureFullFlow(CapturedOutput output) throws Exception {
        Path directory = Path.of(System.getenv("FULL_FLOW_DIR"));
        List<Path> inputs;
        try (Stream<Path> files = Files.list(directory.resolve("inputs"))) {
            inputs = files.sorted().toList();
        }
        assertThat(inputs).hasSizeBetween(1, MAX_INPUTS);

        // 결과 폴더가 이미 있으면 실패한다. 같은 입력을 실수로 다시 호출하지 않기 위해서다.
        Path results = Files.createDirectory(directory.resolve("results"));
        Path searches = Files.createDirectory(directory.resolve("searches"));

        // 나중에 선택 로직을 다시 비교할 수 있게 앱이 읽은 검색 응답을 저장한다.
        AtomicInteger searchCount = new AtomicInteger();
        doAnswer(invocation -> {
            Object response = invocation.callRealMethod();
            Map<String, Object> record = new LinkedHashMap<>();
            record.put("q", invocation.getArgument(0));
            record.put("response", response);
            objectMapper.writeValue(
                    searches.resolve("%03d.json".formatted(searchCount.incrementAndGet())).toFile(), record);
            return response;
        }).when(youTubeClient).search(anyString());

        try {
            for (Path input : inputs) {
                FortuneRequest request = objectMapper.readValue(input.toFile(), FortuneRequest.class);
                FortuneResult result = claudeClient.call(
                        promptBuilder.getSystemPrompt(), promptBuilder.buildUserPrompt(request));
                assertThat(result.getMusic()).isNotNull();
                List<FortuneResponse.TrackItem> tracks =
                        musicRecommendationService.recommend(result.getMusic().getGenres());

                // API 오류는 검증 실패나 빈 태그로 집계되므로, 해당 분석을 저장하지 않고 멈춘다.
                assertThat(output.getAll())
                        .doesNotContain("YouTube API 호출 실패", "Last.fm API 호출 실패");

                objectMapper.writeValue(results.resolve(input.getFileName().toString()).toFile(),
                        Map.of("result", result, "tracks", tracks));
            }
        } finally {
            Files.writeString(directory.resolve("run.log"), output.getAll());
        }
    }
}
