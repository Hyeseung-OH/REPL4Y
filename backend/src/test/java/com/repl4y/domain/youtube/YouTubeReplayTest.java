package com.repl4y.domain.youtube;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.repl4y.domain.youtube.client.YouTubeClient;
import com.repl4y.domain.youtube.service.YouTubeService;
import com.repl4y.global.config.YoutubeConfig;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.web.client.RestClient;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

// 녹화한 YouTube 응답(WireMock, 8090)에 getVideo를 연결해 곡별 videoId를 남긴다.
// 수정 전(3f9527e) 코드에도 그대로 복사해 실행하므로, 버전마다 다른 호출은 reflection을 쓴다.
@EnabledIfEnvironmentVariable(named = "YOUTUBE_REPLAY_DIR", matches = ".+")
class YouTubeReplayTest {

    private static final String STUB_URL = "http://localhost:8090";

    private final ObjectMapper objectMapper = new ObjectMapper();

    @Test
    void replayRecordedSearches() throws Exception {
        Path directory = Path.of(System.getenv("YOUTUBE_REPLAY_DIR"));
        String label = System.getenv("YOUTUBE_REPLAY_LABEL");   // before 또는 after
        RestClient stub = RestClient.builder().baseUrl(STUB_URL).build();
        YouTubeService service = new YouTubeService(
                new YouTubeClient(stub, new YoutubeConfig("stub-key", STUB_URL)));
        stub.delete().uri("/__admin/requests").retrieve().toBodilessEntity();

        JsonNode songs = objectMapper.readTree(directory.resolve("songs.json").toFile());
        List<String> lines = new ArrayList<>();
        for (JsonNode song : songs) {
            YouTubeService.VideoResult result = getVideo(service,
                    song.get("artist").asText(), song.get("title").asText(), song.get("tag").asText());
            lines.add(song.get("id").asText() + "\t" + (result == null ? "" : result.getVideoId()));
        }

        // 곡마다 요청 1번, 녹화에 없는 요청 0번이어야 결과를 쓴다
        assertThat(read(stub, "/__admin/requests").get("meta").get("total").asInt()).isEqualTo(songs.size());
        assertThat(read(stub, "/__admin/requests/unmatched").get("requests").size()).isZero();
        Files.write(directory.resolve("results-" + label + ".tsv"), lines);
    }

    // 현재 코드는 getVideo(TrackCandidate), 수정 전 코드는 getVideo("아티스트 - 곡명")을 사용한다
    private YouTubeService.VideoResult getVideo(YouTubeService service, String artist, String title, String tag)
            throws Exception {
        try {
            Class<?> type = Class.forName("com.repl4y.domain.lastfm.dto.TrackCandidate");
            Object candidate = type.getConstructor(String.class, String.class, String.class)
                    .newInstance(artist, title, tag);
            return (YouTubeService.VideoResult) YouTubeService.class.getMethod("getVideo", type)
                    .invoke(service, candidate);
        } catch (ClassNotFoundException | NoSuchMethodException e) {
            return service.getVideo(artist + " - " + title);
        }
    }

    private JsonNode read(RestClient stub, String path) throws Exception {
        return objectMapper.readTree(stub.get().uri(path).retrieve().body(String.class));
    }
}
