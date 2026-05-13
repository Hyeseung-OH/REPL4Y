package com.repl4y.domain.youtube.service;

import com.repl4y.domain.youtube.client.YouTubeClient;
import com.repl4y.domain.youtube.dto.YouTubeSearchResponse;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class YouTubeService {

    private final YouTubeClient youtubeClient;

    private static final String YOUTUBE_URL_PREFIX = "https://www.youtube.com/watch?v=";

    // 곡명으로 YouTube 영상 URL 반환. 실패 시 null
    public String getVideoUrl(String track) {
        if (track == null) return null;

        YouTubeSearchResponse response = youtubeClient.search(track);

        List<YouTubeSearchResponse.Item> items = response != null ? response.getItems() : null;
        if (items == null || items.isEmpty()) {
            log.warn("YouTube 검색 결과 없음. query={}", track);
            return null;
        }

        YouTubeSearchResponse.Item.Id id = items.get(0).getId();
        if (id == null || id.getVideoId() == null) {
            log.warn("YouTube videoId 없음. query={}", track);
            return null;
        }

        String url = YOUTUBE_URL_PREFIX + id.getVideoId();
        log.info("YouTube URL 획득. url={}", url);
        return url;
    }
}
