package com.repl4y.domain.youtube.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.repl4y.domain.lastfm.dto.TrackCandidate;
import com.repl4y.domain.youtube.client.YouTubeClient;
import com.repl4y.domain.youtube.dto.YouTubeSearchResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;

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

    @Test
    @DisplayName("제목과 채널명의 HTML 표기를 되돌려 비교한다")
    void getVideo_unescapesHtmlEntities() throws Exception {
        String json = """
                {
                  "items": [
                    { "id": {"videoId": "AMP111"}, "snippet": {"title": "Don&#39;t Stop &amp; Go", "channelTitle": "Simon &amp; Garfunkel - Topic"} }
                  ]
                }
                """;

        YouTubeService service = createService(json);

        YouTubeService.VideoResult result = service.getVideo(
                new TrackCandidate("Simon & Garfunkel", "Don't Stop & Go", "folk")
        );

        assertThat(result).isNotNull();
        assertThat(result.getVideoId()).isEqualTo("AMP111");
    }

    @Test
    @DisplayName("영상 제목에 피처링과 (K) 표기가 다르거나 없어도 선택한다")
    void getVideo_ignoresFeatureAndVersionMarks() throws Exception {
        for (String title : List.of(
                "Jay Park - All I Wanna Do (Feat. Hoody, Loco) Official MV",
                "Jay Park - All I Wanna Do (Feat. Hoody &amp; Loco)",
                "Jay Park - All I Wanna Do MV"
        )) {
            YouTubeService service = createService("""
                    {"items": [{ "id": {"videoId": "JAY111"}, "snippet": {"title": "%s", "channelTitle": "Jay Park"} }]}
                    """.formatted(title));

            for (String track : List.of(
                    "ALL I WANNA DO (K) (feat. Hoody & Loco)",
                    "All I Wanna Do [ft. Hoody]",
                    "All I Wanna Do feat. Hoody & Loco"
            )) {
                assertThat(service.getVideo(new TrackCandidate("Jay Park", track, "krnb")))
                        .as("%s / %s", title, track)
                        .isNotNull();
            }
        }
    }

    @Test
    @DisplayName("곡명 전체가 일치하는 영상이 있으면 채널 점수가 높은 부분 일치보다 먼저 선택한다")
    void getVideo_prefersFullTitleMatch() throws Exception {
        String json = """
                {
                  "items": [
                    { "id": {"videoId": "PART111"}, "snippet": {"title": "All I Wanna Do", "channelTitle": "Jay Park - Topic"} },
                    { "id": {"videoId": "FULL111"}, "snippet": {"title": "Jay Park - All I Wanna Do (K) (feat. Hoody &amp; Loco)", "channelTitle": "1theK"} }
                  ]
                }
                """;

        YouTubeService service = createService(json);

        YouTubeService.VideoResult result = service.getVideo(
                new TrackCandidate("Jay Park", "ALL I WANNA DO (K) (feat. Hoody & Loco)", "krnb")
        );

        assertThat(result).isNotNull();
        assertThat(result.getVideoId()).isEqualTo("FULL111");
    }

    @Test
    @DisplayName("피처링 표기를 빼도 곡명이 다르거나 곡명의 다른 괄호가 빠진 영상은 선택하지 않는다")
    void getVideo_keepsRejectingDifferentSongs() throws Exception {
        String json = """
                {
                  "items": [
                    { "id": {"videoId": "OTHER11"}, "snippet": {"title": "Jay Park - All I Wanna Be (feat. Hoody)", "channelTitle": "Jay Park"} },
                    { "id": {"videoId": "OTHER22"}, "snippet": {"title": "Jay Park - Me Like Yuh", "channelTitle": "Jay Park"} }
                  ]
                }
                """;

        YouTubeService service = createService(json);

        assertThat(service.getVideo(
                new TrackCandidate("Jay Park", "ALL I WANNA DO (K) (feat. Hoody & Loco)", "krnb")
        )).isNull();
        assertThat(service.getVideo(
                new TrackCandidate("Jay Park", "Me Like Yuh (Japanese Ver.)", "krnb")
        )).isNull();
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