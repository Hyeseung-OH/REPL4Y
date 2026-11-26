package com.repl4y.domain.youtube.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.repl4y.domain.lastfm.dto.TrackCandidate;
import com.repl4y.domain.youtube.client.YouTubeClient;
import com.repl4y.domain.youtube.dto.YouTubeSearchResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class YouTubeServiceTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    @DisplayName("공식 Topic 채널이면 첫 번째 검색 결과가 아니어도 선택한다")
    void getVideo_selectsTopicChannelEvenWhenItIsNotFirst() throws Exception {
        String json = """
                {
                  "items": [
                    { "id": {"videoId": "AAA111"}, "snippet": {"title": "Stand Still | MAVHOUSE", "channelTitle": "TRIBL"} },
                    { "id": {"videoId": "BBB222"}, "snippet": {"title": "Stand Still [Movement Visual]", "channelTitle": "Sabrina Claudio"} },
                    { "id": {"videoId": "CCC333"}, "snippet": {"title": "Stand Still", "channelTitle": "The Black Skirts - Topic"} }
                  ]
                }
                """;

        YouTubeService service = createService(json);

        YouTubeService.VideoResult result = service.getVideo(
                new TrackCandidate("The Black Skirts", "Stand Still", "k-indie")
        );

        assertThat(result).isNotNull();
        assertThat(result.getVideoId()).isEqualTo("CCC333");
    }

    @Test
    @DisplayName("공식 유통 채널이고 제목에 아티스트와 곡명이 있으면 선택한다")
    void getVideo_selectsTrustedDistributorChannel() throws Exception {
        String json = """
                {
                  "items": [
                    { "id": {"videoId": "HYU111"}, "snippet": {"title": "HYUKOH(혁오) - TOMBOY Official MV", "channelTitle": "1theK (원더케이)"} }
                  ]
                }
                """;

        YouTubeService service = createService(json);

        YouTubeService.VideoResult result = service.getVideo(
                new TrackCandidate("HYUKOH", "TOMBOY", "k-indie")
        );

        assertThat(result).isNotNull();
        assertThat(result.getVideoId()).isEqualTo("HYU111");
    }

    @Test
    @DisplayName("제목이 맞아 보여도 공식 채널 신호가 없으면 null을 반환한다")
    void getVideo_returnsNullWhenOnlyFanUploadMatches() throws Exception {
        String json = """
                {
                  "items": [
                    { "id": {"videoId": "BAD111"}, "snippet": {"title": "Def. - I'll Be Fine", "channelTitle": "RandomFanChannel"} }
                  ]
                }
                """;

        YouTubeService service = createService(json);

        YouTubeService.VideoResult result = service.getVideo(
                new TrackCandidate("Def.", "I'll Be Fine", "krnb")
        );

        assertThat(result).isNull();
    }

    @Test
    @DisplayName("문자열 입력도 artist - title 형식이면 검증 로직을 그대로 사용한다")
    void getVideo_stringInputUsesSameValidation() throws Exception {
        String json = """
                {
                  "items": [
                    { "id": {"videoId": "BJO111"}, "snippet": {"title": "Army of Me", "channelTitle": "Björk - Topic"} }
                  ]
                }
                """;

        YouTubeService service = createService(json);

        YouTubeService.VideoResult result = service.getVideo("Björk - Army of Me");

        assertThat(result).isNotNull();
        assertThat(result.getVideoId()).isEqualTo("BJO111");
    }

    @Test
    @DisplayName("track이 null이면 null을 반환한다")
    void getVideo_returnsNullWhenTrackIsNull() throws Exception {
        YouTubeService service = createService("""
                {
                  "items": []
                }
                """);

        YouTubeService.VideoResult result = service.getVideo((String) null);

        assertThat(result).isNull();
    }

    private YouTubeService createService(String json) throws Exception {
        YouTubeSearchResponse response = objectMapper.readValue(json, YouTubeSearchResponse.class);
        return new YouTubeService(new FakeYouTubeClient(response));
    }

    private static class FakeYouTubeClient extends YouTubeClient {

        private final YouTubeSearchResponse response;

        private FakeYouTubeClient(YouTubeSearchResponse response) {
            super(null, null);
            this.response = response;
        }

        @Override
        public YouTubeSearchResponse search(String query) {
            return response;
        }
    }
}