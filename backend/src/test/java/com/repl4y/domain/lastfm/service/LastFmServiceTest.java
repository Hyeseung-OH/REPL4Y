package com.repl4y.domain.lastfm.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.repl4y.domain.lastfm.client.LastFmClient;
import com.repl4y.domain.lastfm.dto.LastFmResponse;
import com.repl4y.domain.lastfm.dto.TrackCandidate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;

class LastFmServiceTest {

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    @DisplayName("Last.fm page 1 결과 중 상위 30곡만 후보로 사용한다")
    void findCandidatesByTag_usesOnlyTopThirtyTracks()
            throws Exception {

        LastFmResponse response =
                createResponseWithTracks(31);

        LastFmService service =
                createService(response);

        List<TrackCandidate> candidates =
                service.findCandidatesByTag("k-indie");

        assertThat(candidates).hasSize(30);

        assertThat(candidates)
                .extracting(TrackCandidate::getTitle)
                .doesNotContain("title-31");

        assertThat(candidates)
                .extracting(TrackCandidate::getTitle)
                .contains(
                        "title-1",
                        "title-30"
                );
    }

    @Test
    @DisplayName("곡명이나 아티스트명이 없는 Last.fm 항목은 후보에서 제외한다")
    void findCandidatesByTag_excludesInvalidTracks()
            throws Exception {

        String json = """
                {
                  "tracks": {
                    "track": [
                      {
                        "name": "",
                        "artist": {
                          "name": "artist-1"
                        }
                      },
                      {
                        "name": "title-2"
                      },
                      {
                        "name": "title-3",
                        "artist": {
                          "name": ""
                        }
                      },
                      {
                        "name": "valid-title",
                        "artist": {
                          "name": "valid-artist"
                        }
                      }
                    ]
                  }
                }
                """;

        LastFmResponse response =
                objectMapper.readValue(
                        json,
                        LastFmResponse.class
                );

        LastFmService service =
                createService(response);

        List<TrackCandidate> candidates =
                service.findCandidatesByTag("krnb");

        assertThat(candidates).hasSize(1);

        TrackCandidate candidate =
                candidates.getFirst();

        assertThat(candidate.getArtist())
                .isEqualTo("valid-artist");

        assertThat(candidate.getTitle())
                .isEqualTo("valid-title");

        assertThat(candidate.getSourceTag())
                .isEqualTo("krnb");
    }

    @Test
    @DisplayName("Last.fm 후보는 아티스트와 곡명을 조합한 표시 이름을 제공한다")
    void trackCandidate_providesDisplayName()
            throws Exception {

        String json = """
                {
                  "tracks": {
                    "track": [
                      {
                        "name": "Everything",
                        "artist": {
                          "name": "The Black Skirts"
                        }
                      }
                    ]
                  }
                }
                """;

        LastFmResponse response =
                objectMapper.readValue(
                        json,
                        LastFmResponse.class
                );

        LastFmService service =
                createService(response);

        TrackCandidate candidate =
                service.findCandidatesByTag("korean indie")
                        .getFirst();

        assertThat(candidate.displayName())
                .isEqualTo(
                        "The Black Skirts - Everything"
                );
    }

    @Test
    @DisplayName("Last.fm 응답에 곡이 없으면 빈 후보 목록을 반환한다")
    void findCandidatesByTag_returnsEmptyListWhenNoTracks()
            throws Exception {

        String json = """
                {
                  "tracks": {
                    "track": []
                  }
                }
                """;

        LastFmResponse response =
                objectMapper.readValue(
                        json,
                        LastFmResponse.class
                );

        LastFmService service =
                createService(response);

        List<TrackCandidate> candidates =
                service.findCandidatesByTag("unknown-tag");

        assertThat(candidates).isEmpty();
    }

    @Test
    @DisplayName("Last.fm 응답 객체가 null이면 빈 후보 목록을 반환한다")
    void findCandidatesByTag_returnsEmptyListWhenResponseIsNull() {
        LastFmService service =
                createService(null);

        List<TrackCandidate> candidates =
                service.findCandidatesByTag("k-indie");

        assertThat(candidates).isEmpty();
    }

    @Test
    @DisplayName("Last.fm tracks 객체가 없으면 빈 후보 목록을 반환한다")
    void findCandidatesByTag_returnsEmptyListWhenTracksIsNull()
            throws Exception {

        String json = """
                {}
                """;

        LastFmResponse response =
                objectMapper.readValue(
                        json,
                        LastFmResponse.class
                );

        LastFmService service =
                createService(response);

        List<TrackCandidate> candidates =
                service.findCandidatesByTag("k-indie");

        assertThat(candidates).isEmpty();
    }

    @Test
    @DisplayName("태그 앞뒤 공백을 제거하고 Last.fm API를 호출한다")
    void findCandidatesByTag_stripsTagWhitespace()
            throws Exception {

        String json = """
                {
                  "tracks": {
                    "track": [
                      {
                        "name": "Everything",
                        "artist": {
                          "name": "The Black Skirts"
                        }
                      }
                    ]
                  }
                }
                """;

        LastFmResponse response =
                objectMapper.readValue(
                        json,
                        LastFmResponse.class
                );

        LastFmClient client = new LastFmClient(
                null,
                null
        ) {
            @Override
            public LastFmResponse getTopTracksByTag(
                    String tag
            ) {
                assertThat(tag)
                        .isEqualTo("korean indie");

                return response;
            }
        };

        LastFmService service =
                new LastFmService(
                        client,
                        null
                );

        List<TrackCandidate> candidates =
                service.findCandidatesByTag(
                        "  korean indie  "
                );

        assertThat(candidates).hasSize(1);
    }

    @Test
    @DisplayName("곡명과 아티스트명의 앞뒤 공백 및 연속 공백을 정리한다")
    void findCandidatesByTag_normalizesTrackText()
            throws Exception {

        String json = """
                {
                  "tracks": {
                    "track": [
                      {
                        "name": "  for   lovers   who hesitate  ",
                        "artist": {
                          "name": "  JANNABI  "
                        }
                      }
                    ]
                  }
                }
                """;

        LastFmResponse response =
                objectMapper.readValue(
                        json,
                        LastFmResponse.class
                );

        LastFmService service =
                createService(response);

        TrackCandidate candidate =
                service.findCandidatesByTag("k-indie")
                        .getFirst();

        assertThat(candidate.getArtist())
                .isEqualTo("JANNABI");

        assertThat(candidate.getTitle())
                .isEqualTo(
                        "for lovers who hesitate"
                );

        assertThat(candidate.displayName())
                .isEqualTo(
                        "JANNABI - for lovers who hesitate"
                );
    }

    @Test
    @DisplayName("태그가 null이면 Last.fm을 호출하지 않고 빈 목록을 반환한다")
    void findCandidatesByTag_returnsEmptyListForNullTag() {
        LastFmService service =
                createServiceWithFailingClient();

        assertThat(
                service.findCandidatesByTag(null)
        ).isEmpty();
    }

    @Test
    @DisplayName("태그가 공백이면 Last.fm을 호출하지 않고 빈 목록을 반환한다")
    void findCandidatesByTag_returnsEmptyListForBlankTag() {
        LastFmService service =
                createServiceWithFailingClient();

        assertThat(
                service.findCandidatesByTag("   ")
        ).isEmpty();
    }

    private LastFmService createService(
            LastFmResponse response
    ) {
        LastFmClient client = new LastFmClient(
                null,
                null
        ) {
            @Override
            public LastFmResponse getTopTracksByTag(
                    String tag
            ) {
                return response;
            }
        };

        return new LastFmService(
                client,
                null
        );
    }

    private LastFmService createServiceWithFailingClient() {
        LastFmClient client = new LastFmClient(
                null,
                null
        ) {
            @Override
            public LastFmResponse getTopTracksByTag(
                    String tag
            ) {
                throw new AssertionError(
                        "Last.fm API가 호출되면 안 됩니다."
                );
            }
        };

        return new LastFmService(
                client,
                null
        );
    }

    private LastFmResponse createResponseWithTracks(
            int count
    ) throws Exception {

        String trackJson = IntStream
                .rangeClosed(1, count)
                .mapToObj(index -> """
                        {
                          "name": "title-%d",
                          "artist": {
                            "name": "artist-%d"
                          }
                        }
                        """.formatted(index, index))
                .collect(Collectors.joining(","));

        String json = """
                {
                  "tracks": {
                    "track": [
                      %s
                    ]
                  }
                }
                """.formatted(trackJson);

        return objectMapper.readValue(
                json,
                LastFmResponse.class
        );
    }
}