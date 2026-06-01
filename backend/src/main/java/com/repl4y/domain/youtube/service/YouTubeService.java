package com.repl4y.domain.youtube.service;

import com.repl4y.domain.youtube.client.YouTubeClient;
import com.repl4y.domain.youtube.dto.YouTubeSearchResponse;
import lombok.AllArgsConstructor;
import lombok.Getter;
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

    @Getter
    @AllArgsConstructor
    public static class VideoResult {
        private final String videoUrl;
        private final String videoId;
    }

    public VideoResult getVideo(String track) {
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

        String videoId  = id.getVideoId();
        String videoUrl = YOUTUBE_URL_PREFIX + videoId;
        log.info("YouTube URL 획득. url={}", videoUrl);
        return new VideoResult(videoUrl, videoId);
    }
}
