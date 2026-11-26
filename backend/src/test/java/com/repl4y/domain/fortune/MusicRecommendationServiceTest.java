package com.repl4y.domain.fortune;

import com.repl4y.domain.fortune.dto.response.FortuneResponse;
import com.repl4y.domain.fortune.dto.response.FortuneResult;
import com.repl4y.domain.fortune.service.MusicRecommendationService;
import com.repl4y.domain.lastfm.dto.TrackCandidate;
import com.repl4y.domain.lastfm.service.GenreNormalizer;
import com.repl4y.domain.lastfm.service.LastFmService;
import com.repl4y.domain.youtube.service.YouTubeService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class MusicRecommendationServiceTest {

    @Test
    @DisplayName("YouTube 검증 실패 후보는 버리고 다음 Last.fm 후보를 선택한다")
    void recommend_skipsCandidateWhenYoutubeValidationFails() {
        TrackCandidate invalid = new TrackCandidate("Fake Artist", "Fake Song", "k-indie");
        TrackCandidate valid = new TrackCandidate("HYUKOH", "TOMBOY", "k-indie");

        FakeLastFmService lastFmService = new FakeLastFmService();
        lastFmService.resolve("indie", "dreamy", List.of("k-indie"));
        lastFmService.candidates("k-indie", List.of(invalid, valid));

        FakeYouTubeService youTubeService = new FakeYouTubeService();
        youTubeService.success(valid, "VIDEO123");

        MusicRecommendationService service = new MusicRecommendationService(
                lastFmService,
                youTubeService,
                new GenreNormalizer()
        );

        List<FortuneResponse.TrackItem> result = service.recommend(
                List.of(genre("Indie", "dreamy"))
        );

        assertThat(result).hasSize(1);
        assertThat(result.getFirst().getTrack()).isEqualTo("HYUKOH - TOMBOY");
        assertThat(result.getFirst().getVideoId()).isEqualTo("VIDEO123");

        assertThat(youTubeService.calls).containsExactly(
                "Fake Artist - Fake Song",
                "HYUKOH - TOMBOY"
        );
    }

    @Test
    @DisplayName("이미 선택한 아티스트는 다음 장르 후보에서 제외한다")
    void recommend_skipsAlreadyUsedArtist() {
        TrackCandidate first = new TrackCandidate("Artist A", "Song One", "k-indie");
        TrackCandidate duplicatedArtist = new TrackCandidate("Artist A", "Song Two", "k-pop");
        TrackCandidate second = new TrackCandidate("Artist B", "Song Three", "k-pop");

        FakeLastFmService lastFmService = new FakeLastFmService();
        lastFmService.resolve("indie", "dreamy", List.of("k-indie"));
        lastFmService.resolve("pop", "bright", List.of("k-pop"));
        lastFmService.candidates("k-indie", List.of(first));
        lastFmService.candidates("k-pop", List.of(duplicatedArtist, second));

        FakeYouTubeService youTubeService = new FakeYouTubeService();
        youTubeService.success(first, "VIDEO111");
        youTubeService.success(duplicatedArtist, "VIDEO222");
        youTubeService.success(second, "VIDEO333");

        MusicRecommendationService service = new MusicRecommendationService(
                lastFmService,
                youTubeService,
                new GenreNormalizer()
        );

        List<FortuneResponse.TrackItem> result = service.recommend(
                List.of(
                        genre("Indie", "dreamy"),
                        genre("Pop", "bright")
                )
        );

        assertThat(result).hasSize(2);
        assertThat(result)
                .extracting(FortuneResponse.TrackItem::getTrack)
                .containsExactly(
                        "Artist A - Song One",
                        "Artist B - Song Three"
                );

        assertThat(youTubeService.calls).containsExactly(
                "Artist A - Song One",
                "Artist B - Song Three"
        );
    }

    @Test
    @DisplayName("곡을 찾지 못한 장르는 빈 항목으로 남겨 장르와 곡의 순서를 맞춘다")
    void recommend_keepsPositionWhenGenreHasNoTrack() {
        TrackCandidate found = new TrackCandidate("Artist B", "Song Three", "k-pop");

        FakeLastFmService lastFmService = new FakeLastFmService();
        lastFmService.resolve("pop", "bright", List.of("k-pop"));
        lastFmService.candidates("k-pop", List.of(found));

        FakeYouTubeService youTubeService = new FakeYouTubeService();
        youTubeService.success(found, "VIDEO333");

        MusicRecommendationService service = new MusicRecommendationService(
                lastFmService,
                youTubeService,
                new GenreNormalizer()
        );

        List<FortuneResponse.TrackItem> result = service.recommend(
                Arrays.asList(
                        genre("Indie", "dreamy"),
                        null,
                        genre("Pop", "bright")
                )
        );

        assertThat(result)
                .extracting(FortuneResponse.TrackItem::getTrack)
                .containsExactly(null, null, "Artist B - Song Three");
        assertThat(result)
                .extracting(FortuneResponse.TrackItem::getVideoId)
                .containsExactly(null, null, "VIDEO333");
    }

    private static FortuneResult.Genre genre(String en, String moodEn) {
        return FortuneResult.Genre.builder()
                .en(en)
                .moodEn(moodEn)
                .build();
    }

    private static class FakeLastFmService extends LastFmService {

        private final Map<String, List<String>> tagsByGenreAndMood = new HashMap<>();
        private final Map<String, List<TrackCandidate>> candidatesByTag = new HashMap<>();

        private FakeLastFmService() {
            super(null, null);
        }

        private void resolve(String genre, String mood, List<String> tags) {
            tagsByGenreAndMood.put(key(genre, mood), tags);
        }

        private void candidates(String tag, List<TrackCandidate> candidates) {
            candidatesByTag.put(tag, candidates);
        }

        @Override
        public List<String> resolveTags(String genre, String mood) {
            return tagsByGenreAndMood.getOrDefault(key(genre, mood), List.of());
        }

        @Override
        public List<TrackCandidate> findCandidatesByTag(String tag) {
            return candidatesByTag.getOrDefault(tag, List.of());
        }

        private String key(String genre, String mood) {
            return String.valueOf(genre) + "|" + String.valueOf(mood);
        }
    }

    private static class FakeYouTubeService extends YouTubeService {

        private final Map<String, VideoResult> resultsByTrack = new HashMap<>();
        private final List<String> calls = new ArrayList<>();

        private FakeYouTubeService() {
            super(null);
        }

        private void success(TrackCandidate candidate, String videoId) {
            resultsByTrack.put(
                    candidate.displayName(),
                    new VideoResult(
                            "https://www.youtube.com/watch?v=" + videoId,
                            videoId
                    )
            );
        }

        @Override
        public VideoResult getVideo(TrackCandidate candidate) {
            calls.add(candidate.displayName());
            return resultsByTrack.get(candidate.displayName());
        }
    }
}