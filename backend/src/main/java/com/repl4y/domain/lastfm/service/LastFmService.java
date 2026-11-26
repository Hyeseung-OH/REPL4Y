package com.repl4y.domain.lastfm.service;

import com.repl4y.domain.lastfm.client.LastFmClient;
import com.repl4y.domain.lastfm.dto.LastFmResponse;
import com.repl4y.domain.lastfm.dto.TrackCandidate;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ThreadLocalRandom;
import java.util.stream.IntStream;

@Slf4j
@Service
@RequiredArgsConstructor
public class LastFmService {

    private final LastFmClient lastFmClient;
    private final GenreTagResolver genreTagResolver;

    private static final int TOP_CANDIDATE_POOL_SIZE = 30;

    // Last.fm 태그의 page 1 상위 30곡을 후보로 변환하고 후보 순서를 무작위로 섞어서 반환
    public List<TrackCandidate> findCandidatesByTag(String tag) {
        if (tag == null || tag.isBlank()) return List.of();

        String normalizedTag = tag.strip();
        LastFmResponse response = lastFmClient.getTopTracksByTag(normalizedTag);

        if (isEmpty(response)) {
            log.warn("Last.fm 결과 없음. tag={}", normalizedTag);
            return List.of();
        }

        List<LastFmResponse.Track> tracks = response.getTracks().getTrack();

        List<TrackCandidate> candidates = new ArrayList<>(
                tracks.stream()
                        .limit(TOP_CANDIDATE_POOL_SIZE)
                        .map(track -> toCandidate(track, normalizedTag))
                        .filter(Objects::nonNull)
                        .toList()
        );

        Collections.shuffle(candidates, ThreadLocalRandom.current());

        log.info(
                "Last.fm 후보 생성 완료. tag={}, candidateCount={}",
                normalizedTag,
                candidates.size()
        );

        return List.copyOf(candidates);
    }

    public List<String> resolveTags(String genre, String mood) {
        return genreTagResolver.resolve(genre, mood);
    }

    public String pickRandomTrack(List<String> moodEnList, List<String> genreEnList) {
        if (genreEnList != null) {
            for (int index = 0;
            index < genreEnList.size();
            index++) {
                String genre = genreEnList.get(index);
                String mood = getMoodAt(moodEnList, index);
                String result = pickFirstFromTagPlan(genre, mood);

                if (result != null) return result;
            }
        }

        if ((genreEnList == null || genreEnList.isEmpty()) && moodEnList != null) {
            for (String mood : moodEnList) {
                String result = pickFirstFromTagPlan(null, mood);

                if (result != null) return result;
            }
        }

        log.warn(
                "Last.fm 모든 태그 검색 실패. moodEnList={}, genreEnList={}", moodEnList, genreEnList);

        return null;
    }

    public List<String> pickTrackPerGenre(List<String> genreEnList, List<String> moodEnList) {
        if (genreEnList == null) return List.of();

        return IntStream.range(0, genreEnList.size())
                .mapToObj(index -> {
                    String genre = genreEnList.get(index);
                    String mood = getMoodAt(moodEnList, index);
                    String result = pickFirstFromTagPlan(genre, mood);

                    if (result != null) return result;

                    log.warn("Last.fm 장르 + mood 전부 실패. genre={}, mood={}", genre, mood);

                    return null;
                })
                .toList();
    }

    private String pickFirstFromTagPlan(String genre, String mood) {
        List<String> tags = genreTagResolver.resolve(genre, mood);

        for (String tag : tags) {
            List<TrackCandidate> candidates = findCandidatesByTag(tag);

            if (candidates.isEmpty()) {
                log.info("Last.fm 다음 fallback 태그 시도. failedTag={}", tag);
                continue;
            }

            TrackCandidate selected = candidates.getFirst();

            log.info("Last.fm fallback 선택 완료. genre={}, mood={}, sourceTag={}, track={}", genre, mood, selected.getSourceTag(), selected.displayName());

            return selected.displayName();
        }

        return null;
    }

    private TrackCandidate toCandidate(LastFmResponse.Track track, String sourceTag) {
        if (track == null) return null;

        String title = normalizeText(track.getName());

        if (title == null) {
            log.debug("Last.fm 후보 제외: 곡명 없음. tag={}", sourceTag);
            return null;
        }

        if (track.getArtist() == null) {
            log.debug("Last.fm 후보 제외: 아티스트 객체 없음. tag={}, title={}", sourceTag, title);
            return null;
        }

        String artist = normalizeText(track.getArtist().getName());

        if (artist == null) {
            log.debug("Last.fm 후보 제외: 아티스트명 없음. tag={}, title={}", sourceTag, title);
            return null;
        }

        return new TrackCandidate(artist, title, sourceTag);
    }

    private String normalizeText(String value) {
        if (value == null || value.isBlank()) return null;

        return value.strip().replaceAll("\\s+", " ");
    }

    private String getMoodAt(List<String> moodEnList, int index) {
        if (moodEnList == null || index >= moodEnList.size()) return null;

        String mood = moodEnList.get(index);

        if (mood == null || mood.isBlank()) return null;

        return mood.strip();
    }

    private boolean isEmpty(LastFmResponse response) {
        return response == null
                || response.getTracks() == null
                || response.getTracks().getTrack() == null
                || response.getTracks().getTrack().isEmpty();
    }
}
