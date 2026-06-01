package com.repl4y.domain.lastfm.client;

import com.repl4y.domain.lastfm.dto.LastFmResponse;
import com.repl4y.global.config.LastFmConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.util.concurrent.ThreadLocalRandom;

@Slf4j
@Component
@RequiredArgsConstructor
public class LastFmClient {

    private final RestClient lastFmRestClient;
    private final LastFmConfig lastFmConfig;

    private static final String TOP_TRACKS_PATH = "/2.0/";

    public LastFmResponse getTopTracksByTag(String tag) {
        try {
            return lastFmRestClient.get()
                    .uri(uriBuilder -> uriBuilder
                            .path(TOP_TRACKS_PATH)
                            .queryParam("method", "tag.getTopTracks")
                            .queryParam("tag", tag)
                            .queryParam("limit", 50)
                            .queryParam("page", ThreadLocalRandom.current().nextInt(1, 3))
                            .queryParam("api_key", lastFmConfig.getApi().getKey())
                            .queryParam("format", "json")
                            .build())
                    .retrieve()
                    .body(LastFmResponse.class);
        } catch (RestClientException e) {
            log.error("Last.fm API 호출 실패. tag={}, error={}", tag, e.getMessage());
            return null;
        }
    }
}
