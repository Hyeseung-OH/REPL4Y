package com.repl4y.domain.lastfm.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.repl4y.domain.lastfm.client.LastFmClient;
import com.repl4y.domain.lastfm.dto.LastFmResponse;
import com.repl4y.global.config.LastFmConfig;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class LastFmFallbackTest {

    private final ObjectMapper objectMapper =
            new ObjectMapper();

    private final GenreTagResolver genreTagResolver =
            new GenreTagResolver(
                    new GenreNormalizer(),
                    new LastFmConfig(
                            null,
                            Map.of(
                                    "r&b", List.of(
                                            "krnb",
                                            "korean rnb"
                                    )
                            )
                    )
            );

    @Test
    @DisplayName("첫 번째 한국 태그에 후보가 있으면 이후 fallback 태그를 조회하지 않는다")
    void pickTrackPerGenre_stopsAtFirstKoreanTag()
            throws Exception {

        LastFmResponse emptyResponse =
                createEmptyResponse();

        LastFmResponse successResponse =
                createTrackResponse(
                        "DEAN",
                        "Instagram"
                );

        List<String> calledTags =
                new ArrayList<>();

        LastFmService service =
                createService(
                        Map.of(
                                "krnb",
                                successResponse
                        ),
                        emptyResponse,
                        calledTags
                );

        List<String> result =
                service.pickTrackPerGenre(
                        List.of("RNB"),
                        List.of("Dreamy")
                );

        assertThat(result)
                .containsExactly(
                        "DEAN - Instagram"
                );

        assertThat(calledTags)
                .containsExactly(
                        "krnb"
                );
    }

    @Test
    @DisplayName("한국 태그에 후보가 없으면 다음 한국 태그를 조회한다")
    void pickTrackPerGenre_fallsBackToNextKoreanTag()
            throws Exception {

        LastFmResponse emptyResponse =
                createEmptyResponse();

        LastFmResponse successResponse =
                createTrackResponse(
                        "Heize",
                        "And July"
                );

        List<String> calledTags =
                new ArrayList<>();

        LastFmService service =
                createService(
                        Map.of(
                                "korean rnb",
                                successResponse
                        ),
                        emptyResponse,
                        calledTags
                );

        List<String> result =
                service.pickTrackPerGenre(
                        List.of("r&b"),
                        List.of("dreamy")
                );

        assertThat(result)
                .containsExactly(
                        "Heize - And July"
                );

        assertThat(calledTags)
                .containsExactly(
                        "krnb",
                        "korean rnb"
                );
    }

    @Test
    @DisplayName("한국 태그와 일반 장르가 모두 실패하면 mood 태그를 조회한다")
    void pickTrackPerGenre_fallsBackToMood()
            throws Exception {

        LastFmResponse emptyResponse =
                createEmptyResponse();

        LastFmResponse successResponse =
                createTrackResponse(
                        "Radiohead",
                        "No Surprises"
                );

        List<String> calledTags =
                new ArrayList<>();

        LastFmService service =
                createService(
                        Map.of(
                                "dreamy",
                                successResponse
                        ),
                        emptyResponse,
                        calledTags
                );

        List<String> result =
                service.pickTrackPerGenre(
                        List.of("RNB"),
                        List.of("Dreamy")
                );

        assertThat(result)
                .containsExactly(
                        "Radiohead - No Surprises"
                );

        assertThat(calledTags)
                .containsExactly(
                        "krnb",
                        "korean rnb",
                        "r&b",
                        "dreamy"
                );
    }

    @Test
    @DisplayName("모든 fallback 태그가 실패하면 해당 장르 결과로 null을 반환한다")
    void pickTrackPerGenre_returnsNullWhenAllTagsFail()
            throws Exception {

        LastFmResponse emptyResponse =
                createEmptyResponse();

        List<String> calledTags =
                new ArrayList<>();

        LastFmService service =
                createService(
                        Map.of(),
                        emptyResponse,
                        calledTags
                );

        List<String> result =
                service.pickTrackPerGenre(
                        List.of("RNB"),
                        List.of("Dreamy")
                );

        assertThat(result)
                .containsExactly(
                        (String) null
                );

        assertThat(calledTags)
                .containsExactly(
                        "krnb",
                        "korean rnb",
                        "r&b",
                        "dreamy"
                );
    }

    private LastFmService createService(
            Map<String, LastFmResponse> responses,
            LastFmResponse defaultResponse,
            List<String> calledTags
    ) {
        LastFmClient client = new LastFmClient(
                null,
                null
        ) {
            @Override
            public LastFmResponse getTopTracksByTag(
                    String tag
            ) {
                calledTags.add(tag);

                return responses.getOrDefault(
                        tag,
                        defaultResponse
                );
            }
        };

        return new LastFmService(
                client,
                genreTagResolver
        );
    }

    private LastFmResponse createTrackResponse(
            String artist,
            String title
    ) throws Exception {

        String json = """
                {
                  "tracks": {
                    "track": [
                      {
                        "name": "%s",
                        "artist": {
                          "name": "%s"
                        }
                      }
                    ]
                  }
                }
                """.formatted(
                title,
                artist
        );

        return objectMapper.readValue(
                json,
                LastFmResponse.class
        );
    }

    private LastFmResponse createEmptyResponse()
            throws Exception {

        String json = """
                {
                  "tracks": {
                    "track": []
                  }
                }
                """;

        return objectMapper.readValue(
                json,
                LastFmResponse.class
        );
    }
}