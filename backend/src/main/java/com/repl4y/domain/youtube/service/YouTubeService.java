package com.repl4y.domain.youtube.service;

import com.repl4y.domain.lastfm.dto.TrackCandidate;
import com.repl4y.domain.youtube.client.YouTubeClient;
import com.repl4y.domain.youtube.dto.YouTubeSearchResponse;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

import java.text.Normalizer;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;

@Slf4j
@Service
@RequiredArgsConstructor
public class YouTubeService {

    private final YouTubeClient youtubeClient;

    private static final String YOUTUBE_URL_PREFIX = "https://www.youtube.com/watch?v=";

    private static final List<String> OFFICIAL_CHANNEL_HINTS = List.of(
            "- topic",
            "vevo",
            "official"
    );

    private static final List<String> TRUSTED_DISTRIBUTOR_CHANNEL_HINTS = List.of(
            "1thek",
            "mnet",
            "kbs",
            "mbc",
            "sbs",
            "labels",
            "entertainment"
    );

    private static final List<String> OFFICIAL_TITLE_HINTS = List.of(
            "official",
            "official mv",
            "official audio",
            "music video",
            "mv",
            "audio"
    );

    private static final List<String> NEGATIVE_TITLE_HINTS = List.of(
            "cover",
            "karaoke",
            "reaction",
            "tutorial",
            "remix",
            "sped up",
            "slowed",
            "nightcore",
            "playlist",
            "full album"
    );

    // Last.fm 곡명의 피처링과 (K) 표기. 영상 제목에서는 다르게 적거나 생략하는 경우가 많다.
    private static final Pattern FEATURE_OR_VERSION_PATTERN = Pattern.compile(
            "(?i)\\s*[(\\[]\\s*(?:(?:feat|ft|featuring)\\b[^)\\]]*|k)\\s*[)\\]]|\\s+(?:feat\\.|ft\\.|featuring\\s).*$"
    );
    private static final Pattern DIACRITICS_PATTERN = Pattern.compile("\\p{M}+");
    private static final Pattern NON_ALPHANUMERIC_PATTERN = Pattern.compile("[^\\p{L}\\p{N}]+");

    @Getter
    @AllArgsConstructor
    public static class VideoResult {
        private final String videoUrl;
        private final String videoId;
    }

    private static class ScoredVideo {
        private final YouTubeSearchResponse.Item item;
        private final int score;

        private  ScoredVideo(YouTubeSearchResponse.Item item,  int score) {
            this.item = item;
            this.score = score;
        }

        private int getScore() {
            return score;
        }
    }

    public VideoResult getVideo(String track) {
        return getVideo(toCandidate(track));
    }

    public VideoResult getVideo(TrackCandidate candidate) {
        if (candidate == null || !hasText(candidate.getArtist()) || !hasText(candidate.getTitle())) return null;

        String query = candidate.getArtist() + " " + candidate.getTitle() + " official";
        YouTubeSearchResponse response = youtubeClient.search(query);
        List<YouTubeSearchResponse.Item> items = response != null ? response.getItems() : null;

        if (items == null || items.isEmpty()) {
            log.warn("YouTube 검색 결과 없음. track={}, query={}", candidate.displayName(), query);
            return null;
        }

        ScoredVideo best = items.stream()
                .map(item -> score(candidate, item))
                .filter(Objects::nonNull)
                .max(Comparator.comparingInt(ScoredVideo::getScore))
                .orElse(null);

        if (best == null) {
            log.warn("YouTube 검증 통과 결과 없음. track={}, query={}", candidate.displayName(), query);
            return null;
        }

        String videoId = best.item.getId().getVideoId();
        String videoUrl = YOUTUBE_URL_PREFIX + videoId;

        log.info("YouTube URL 획득. track={}, url={}, title={}, channel={}", candidate.displayName(), videoUrl, best.item.getSnippet().getTitle(), best.item.getSnippet().getChannelTitle());

        return new VideoResult(videoUrl, videoId);
    }

    private TrackCandidate toCandidate(String track) {
        if (!hasText(track)) return null;

        String[] parts = track.split("\\s+-\\s+", 2);

        if (parts.length != 2 || !hasText(parts[0]) || !hasText(parts[1])) {
            log.warn("YouTube 검증 불가: artist/title 분리 실패. track={}", track);
            return null;
        }

        return new TrackCandidate(parts[0].strip(), parts[1].strip(), null);
    }

    private ScoredVideo score(TrackCandidate candidate, YouTubeSearchResponse.Item item) {
        if (item == null || item.getId() == null || !hasText(item.getId().getVideoId())) return null;

        YouTubeSearchResponse.Item.Snippet snippet = item.getSnippet();

        if (snippet == null) return null;

        String videoTitle = normalize(unescapeHtml(snippet.getTitle()));
        String channel = normalize(unescapeHtml(snippet.getChannelTitle()));
        String artist = normalize(candidate.getArtist());
        String trackTitle = normalize(candidate.getTitle());

        if (!hasText(videoTitle) || !hasText(channel) || !hasText(artist) || !hasText(trackTitle)) return null;
        if (containsAny(videoTitle, NEGATIVE_TITLE_HINTS)) return null;

        boolean titleMatchesFullTrack = matchesText(videoTitle, trackTitle);

        if (!titleMatchesFullTrack && !matchesText(videoTitle, coreTitle(candidate.getTitle()))) return null;

        boolean titleMatchesArtist = matchesText(videoTitle, artist);
        boolean channelMatchesArtist = matchesText(channel, artist);
        boolean topicChannelForArtist = isTopicChannelForArtist(channel, artist);
        boolean vevoChannelForArtist = isVevoChannelForArtist(channel, artist);
        boolean officialChannel = containsAny(channel, OFFICIAL_CHANNEL_HINTS);
        boolean trustedDistributor = containsAny(channel, TRUSTED_DISTRIBUTOR_CHANNEL_HINTS);
        boolean officialTitle = containsAny(videoTitle, OFFICIAL_TITLE_HINTS);

        boolean trusted = topicChannelForArtist
                || vevoChannelForArtist
                || channelMatchesArtist
                || ((officialChannel || trustedDistributor) && titleMatchesArtist);

        if (!trusted) return null;

        int score = 0;
        score +=50;

        // 곡명 전체가 일치하는 영상은 채널 점수와 관계없이 부분 일치보다 우선한다.
        if (titleMatchesFullTrack) score += 200;

        if (topicChannelForArtist) score += 40;
        if (vevoChannelForArtist) score += 40;
        if (channelMatchesArtist) score += 30;
        if (trustedDistributor) score += 20;
        if (officialChannel) score += 10;
        if (titleMatchesArtist) score += 10;
        if (officialTitle) score += 5;

        return new ScoredVideo(item, score);
    }

    // YouTube 검색 API는 제목과 채널명의 &, ' 등을 &amp;, &#39; 형태로 보낸다.
    private String unescapeHtml(String value) {
        return hasText(value) ? HtmlUtils.htmlUnescape(value) : "";
    }

    private String coreTitle(String title) {
        String core = FEATURE_OR_VERSION_PATTERN.matcher(title).replaceAll("").strip();

        return core.isEmpty() ? title : core;
    }

    private boolean isTopicChannelForArtist(String channel, String artist) {
        String topicSuffix = " topic";

        if (!channel.endsWith(topicSuffix)) return false;

        String channelArtist = channel.substring(0, channel.length() - topicSuffix.length()).strip();

        return matchesText(channelArtist, artist)
                || compact(channelArtist).equals(compact(artist));
    }

    private boolean isVevoChannelForArtist(String channel, String artist) {
        String compactChannel = compact(channel);
        String compactArtist = compact(artist);

        return hasText(compactArtist)
                && compactChannel.endsWith("vevo")
                && compactChannel.startsWith(compactArtist);
    }

    private boolean containsAny(String value, List<String> hints) {
        return hints.stream().anyMatch(hint -> matchesText(value, hint));
    }

    private boolean matchesText(String source, String target) {
        String normalizedSource = normalize(source);
        String normalizedTarget = normalize(target);

        if (!hasText(normalizedSource) || !hasText(normalizedTarget)) return  false;
        if (containsPhrase(normalizedSource, normalizedTarget)) return true;

        String compactTarget = compact(normalizedTarget);

        return compactTarget.length() >= 4
                && compact(normalizedSource).contains(compactTarget);
    }

    private boolean containsPhrase(String source, String target) {
        return (" " + source + " ").contains(" " + target + " ");
    }

    private String compact(String value) {
        return normalize(value).replace(" ", "");
    }

    private String normalize(String value) {
        if (!hasText(value)) return  "";

        String normalized = value
                .replace("’", "'")
                .replace("‘", "'")
                .replace("`", "'")
                .replace("´", "'")
                .replace("'", "")
                .replace("&", " and ");

        normalized = Normalizer.normalize(normalized, Normalizer.Form.NFD);
        normalized = DIACRITICS_PATTERN.matcher(normalized).replaceAll("");
        normalized = NON_ALPHANUMERIC_PATTERN.matcher(normalized).replaceAll(" ");

        return normalized
                .toLowerCase(Locale.ROOT)
                .strip()
                .replaceAll("\\s+", " ");
    }

    private boolean hasText(String value) {
        return value != null && !value.isBlank();
    }
}
