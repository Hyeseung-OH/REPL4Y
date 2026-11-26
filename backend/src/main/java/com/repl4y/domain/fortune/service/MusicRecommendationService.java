package com.repl4y.domain.fortune.service;

import com.repl4y.domain.fortune.dto.response.FortuneResponse;
import com.repl4y.domain.fortune.dto.response.FortuneResult;
import com.repl4y.domain.lastfm.dto.TrackCandidate;
import com.repl4y.domain.lastfm.service.GenreNormalizer;
import com.repl4y.domain.lastfm.service.LastFmService;
import com.repl4y.domain.youtube.service.YouTubeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

@Slf4j
@Service
@RequiredArgsConstructor
public class MusicRecommendationService {

    private final LastFmService lastFmService;
    private final YouTubeService youTubeService;
    private final GenreNormalizer genreNormalizer;

    private static final int MAX_YOUTUBE_ATTEMPTS_PER_GENRE = 3;
    private static final int MAX_YOUTUBE_CANDIDATES_PER_TAG = 2;

    private static final Pattern DIACRITICS_PATTERN = Pattern.compile("\\p{M}+");
    private static final Pattern NON_ALPHANUMERIC_PATTERN = Pattern.compile("[^\\p{L}\\p{N}]+");

    private static class RecommendationStats {
        private int requestedGenres;
        private int selectedTracks;
        private int failedGenres;
        private int tagAttempts;
        private int emptyTagResults;
        private int candidatesSeen;
        private int duplicateSkips;
        private int youtubeAttempts;
        private int youtubeValidationFails;
        private int youtubeExceptions;
    }

    public List<FortuneResponse.TrackItem> recommend(List<FortuneResult.Genre> genres) {
        if (genres == null || genres.isEmpty()) {
            log.info("음악 추천 생략. reason=no-genres");
            return List.of();
        }

        RecommendationStats stats = new RecommendationStats();
        stats.requestedGenres = genres.size();

        List<FortuneResponse.TrackItem> items = new ArrayList<>();
        Set<String> usedTrackKeys = new HashSet<>();
        Set<String> usedArtistKeys = new HashSet<>();

        for (FortuneResult.Genre rawGenre : genres) {
            if (rawGenre == null) {
                // tracks[i]는 genres[i]의 곡이므로, 곡이 없어도 빈 항목으로 자리를 남긴다.
                items.add(new FortuneResponse.TrackItem());
                stats.failedGenres++;
                continue;
            }

            String genre = genreNormalizer.normalize(rawGenre.getEn());
            String mood = normalizeMood(rawGenre.getMoodEn());

            FortuneResponse.TrackItem item = pickVerifiedTrackItem(
                    genre,
                    mood,
                    usedTrackKeys,
                    usedArtistKeys,
                    stats
            );

            if (item != null) {
                items.add(item);
                stats.selectedTracks++;
            } else {
                items.add(new FortuneResponse.TrackItem());
                stats.failedGenres++;
            }
        }

        log.info(
                "음악 추천 요약. requestedGenres={}, selectedTracks={}, failedGenres={}, tagAttempts={}, emptyTagResults={}, candidatesSeen={}, duplicateSkips={}, youtubeAttempts={}, youtubeValidationFails={}, youtubeExceptions={}",
                stats.requestedGenres,
                stats.selectedTracks,
                stats.failedGenres,
                stats.tagAttempts,
                stats.emptyTagResults,
                stats.candidatesSeen,
                stats.duplicateSkips,
                stats.youtubeAttempts,
                stats.youtubeValidationFails,
                stats.youtubeExceptions
        );

        return List.copyOf(items);
    }

    private FortuneResponse.TrackItem pickVerifiedTrackItem(
            String genre,
            String mood,
            Set<String> usedTrackKeys,
            Set<String> usedArtistKeys,
            RecommendationStats stats
    ) {
        List<String> tags = lastFmService.resolveTags(genre, mood);

        int attempts = 0;

        for (String tag : tags) {
            stats.tagAttempts++;
            List<TrackCandidate> candidates = lastFmService.findCandidatesByTag(tag);

            if (candidates.isEmpty()) {
                stats.emptyTagResults++;
                log.info("Last.fm 후보 없음. genre={}, mood={}, tag={}", genre, mood, tag);
                continue;
            }

            int attemptsForTag = 0;

            for (TrackCandidate candidate : candidates) {
                stats.candidatesSeen++;

                if (isAlreadyUsed(candidate, usedTrackKeys, usedArtistKeys)) {
                    stats.duplicateSkips++;

                    log.info(
                            "중복 후보 제외. genre={}, mood={}, tag={}, track={}, artist={}",
                            genre,
                            mood,
                            tag,
                            candidate.displayName(),
                            candidate.getArtist()
                    );
                    continue;
                }

                if (attempts >= MAX_YOUTUBE_ATTEMPTS_PER_GENRE
                        || attemptsForTag >= MAX_YOUTUBE_CANDIDATES_PER_TAG) {
                    break;
                }

                attempts++;
                attemptsForTag++;
                stats.youtubeAttempts++;

                try {
                    YouTubeService.VideoResult videoResult = youTubeService.getVideo(candidate);

                    if (videoResult == null) {
                        stats.youtubeValidationFails++;

                        log.info(
                                "YouTube 검증 실패. genre={}, mood={}, tag={}, track={}",
                                genre,
                                mood,
                                tag,
                                candidate.displayName()
                        );
                        continue;
                    }

                    markAsUsed(candidate, usedTrackKeys, usedArtistKeys);

                    log.info(
                            "음악 추천 확정. genre={}, mood={}, tag={}, track={}, videoId={}",
                            genre,
                            mood,
                            tag,
                            candidate.displayName(),
                            videoResult.getVideoId()
                    );

                    return new FortuneResponse.TrackItem(
                            candidate.displayName(),
                            videoResult.getVideoUrl(),
                            videoResult.getVideoId()
                    );
                } catch (Exception e) {
                    stats.youtubeExceptions++;

                    log.warn(
                            "YouTube 검증 중 예외 발생. genre={}, mood={}, tag={}, track={}, error={}",
                            genre,
                            mood,
                            tag,
                            candidate.displayName(),
                            e.getMessage()
                    );
                }
            }

            if (attempts >= MAX_YOUTUBE_ATTEMPTS_PER_GENRE) {
                break;
            }
        }

        log.warn("YouTube 검증 통과 후보 없음. genre={}, mood={}, attempts={}", genre, mood, attempts);
        return null;
    }

    private boolean isAlreadyUsed(
            TrackCandidate candidate,
            Set<String> usedTrackKeys,
            Set<String> usedArtistKeys
    ) {
        String trackKey = trackKey(candidate);
        String artistKey = artistKey(candidate);

        return usedTrackKeys.contains(trackKey)
                || usedArtistKeys.contains(artistKey);
    }

    private void markAsUsed(
            TrackCandidate candidate,
            Set<String> usedTrackKeys,
            Set<String> usedArtistKeys
    ) {
        usedTrackKeys.add(trackKey(candidate));
        usedArtistKeys.add(artistKey(candidate));
    }

    private String trackKey(TrackCandidate candidate) {
        return normalizeKey(candidate.getArtist() + " " + candidate.getTitle());
    }

    private String artistKey(TrackCandidate candidate) {
        return normalizeKey(candidate.getArtist());
    }

    private String normalizeMood(String mood) {
        if (mood == null || mood.isBlank()) {
            return null;
        }

        return mood.strip();
    }

    private String normalizeKey(String value) {
        if (value == null || value.isBlank()) {
            return "";
        }

        String normalized = Normalizer.normalize(value, Normalizer.Form.NFD);
        normalized = DIACRITICS_PATTERN.matcher(normalized).replaceAll("");
        normalized = NON_ALPHANUMERIC_PATTERN.matcher(normalized).replaceAll(" ");

        return normalized
                .toLowerCase(Locale.ROOT)
                .strip()
                .replaceAll("\\s+", " ");
    }
}