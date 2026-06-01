package com.repl4y.domain.lastfm.service;

import com.repl4y.domain.lastfm.client.LastFmClient;
import com.repl4y.domain.lastfm.dto.LastFmResponse;
import com.repl4y.global.config.LastFmConfig;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.concurrent.ThreadLocalRandom;

@Slf4j
@Service
@RequiredArgsConstructor
public class LastFmService {

    private final LastFmClient lastFmClient;
    private final LastFmConfig lastFmConfig;

    // genreEn → moodEn 순서로 순회하며 결과 있는 첫 태그로 랜덤 1곡 반환
    // 반환 형식: "아티스트 - 곡제목" / 모두 실패 시 null
    public String pickRandomTrack(List<String> moodEnList, List<String> genreEnList) {
        // genre 우선 순회
        if (genreEnList != null) {
            for (String tag : genreEnList) {
                String result = tryPickWithKPrefix(tag);
                if (result != null) return result;
            }
        }

        // genre 전부 실패 시 mood 순회
        if (moodEnList != null) {
            for (String tag : moodEnList) {
                String result = tryPickWithKPrefix(tag);
                if (result != null) return result;
            }
        }

        log.warn("Last.fm 모든 태그 검색 실패. moodEnList={}, genreEnList={}", moodEnList, genreEnList);
        return null;
    }

    private String tryPickWithKPrefix(String tag) {
        if (lastFmConfig.getKPrefixTags().contains(tag)) {
            String result = tryPick("k-" + tag);
            if (result != null) return result;
        }
        return tryPick(tag);
    }

    private String tryPick(String tag) {
        LastFmResponse response = lastFmClient.getTopTracksByTag(tag);

        if (isEmpty(response)) {
            log.warn("Last.fm 결과 없음. tag={}", tag);
            return null;
        }

        List<LastFmResponse.Track> tracks = response.getTracks().getTrack();
        LastFmResponse.Track picked = tracks.get(ThreadLocalRandom.current().nextInt(tracks.size()));

        String artist = picked.getArtist() != null ? picked.getArtist().getName() : "Unknown";
        String result = artist + " - " + picked.getName();
        log.info("Last.fm 곡 선택 완료. tag={}, track={}", tag, result);
        return result;
    }

    private boolean isEmpty(LastFmResponse response) {
        return response == null
                || response.getTracks() == null
                || response.getTracks().getTrack() == null
                || response.getTracks().getTrack().isEmpty();
    }
}
