package com.repl4y.domain.youtube.client;

import com.repl4y.domain.youtube.dto.YouTubeSearchResponse;
import com.repl4y.global.config.YoutubeConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

@Slf4j
@Component
@RequiredArgsConstructor
public class YouTubeClient {

    private final RestClient youTubeRestClient;
    private final YoutubeConfig youtubeConfig;

    private static final String SEARCH_PATH = "/youtube/v3/search";

    public YouTubeSearchResponse search(String query) {
        try {
            return youTubeRestClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path(SEARCH_PATH)
                            .queryParam("part", "id,snippet")
                            .queryParam("q", query)
                            .queryParam("order", "relevance")
                            .queryParam("type", "video")
                            .queryParam("maxResults", 10)
                            .queryParam("key", youtubeConfig.getKey())
                            .build())
                    .retrieve()
                    .body(YouTubeSearchResponse.class);
        } catch (RestClientException e) {
            log.error("YouTube API 호출 실패. query={}, error={}", query, e.getMessage());
            return null;
        }
    }
}
