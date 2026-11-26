package com.repl4y.domain.fortune;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.repl4y.domain.fortune.dto.request.FortuneRequest;
import com.repl4y.domain.fortune.dto.response.FortuneResponse;
import com.repl4y.domain.fortune.service.FortuneAsyncService;
import com.repl4y.domain.fortune.service.FortuneService;
import com.repl4y.domain.lastfm.service.LastFmService;
import com.repl4y.domain.youtube.service.YouTubeService;
import lombok.extern.slf4j.Slf4j;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Tag;

import static org.assertj.core.api.Assertions.assertThat;

@Slf4j
@SpringBootTest
@ActiveProfiles("local")
@Tag("external-api")
class FortuneIntegrationTest {

    @Autowired FortuneService fortuneService;
    @Autowired FortuneAsyncService fortuneAsyncService;
    @Autowired LastFmService lastFmService;
    @Autowired YouTubeService youTubeService;
    @Autowired ObjectMapper objectMapper;

    // ──────────────────────────────────────────────
    // 1. Last.fm 단독 테스트
    // ──────────────────────────────────────────────
    @Test
    @DisplayName("Last.fm - moodEn 태그로 곡 조회")
    void lastFm_pickRandomTrack_mood() {
        String track = lastFmService.pickRandomTrack(
                List.of("melancholic", "dreamy", "atmospheric"),
                List.of("indie", "alternative", "folk")
        );
        log.info("Last.fm 결과: {}", track);
        assertThat(track).isNotNull();
    }

    @Test
    @DisplayName("Last.fm - 존재하지 않는 태그는 다음 태그로 fallback")
    void lastFm_pickRandomTrack_fallback() {
        String track = lastFmService.pickRandomTrack(
                List.of("태그없음xyzxyz123", "dreamy"),
                List.of("indie")
        );
        log.info("Last.fm fallback 결과: {}", track);
        assertThat(track).isNotNull();
    }

    @Test
    @DisplayName("Last.fm - 모든 태그 실패 시 null 반환")
    void lastFm_pickRandomTrack_allFail() {
        String track = lastFmService.pickRandomTrack(
                List.of("태그없음xyzxyz123"),
                List.of("태그없음abcabc456")
        );
        log.info("Last.fm 전체 실패 결과: {}", track);
        assertThat(track).isNull();
    }

    // ──────────────────────────────────────────────
    // 2. YouTube 단독 테스트
    // ──────────────────────────────────────────────
    @Test
    @DisplayName("YouTube - 곡명으로 영상 URL 조회")
    void youtube_getVideoUrl_success() {
        YouTubeService.VideoResult result = youTubeService.getVideo("Radiohead - Creep");
        log.info("YouTube URL: {}", result != null ? result.getVideoUrl() : null);
        log.info("YouTube videoId: {}", result != null ? result.getVideoId() : null);
        assertThat(result).isNotNull();
        assertThat(result.getVideoUrl()).startsWith("https://www.youtube.com/watch?v=");
        assertThat(result.getVideoId()).isNotBlank();
    }

    @Test
    @DisplayName("YouTube - track null 입력 시 null 반환")
    void youtube_getVideoUrl_nullInput() {
        YouTubeService.VideoResult result = youTubeService.getVideo((String)null);
        assertThat(result).isNull();
    }

    // ──────────────────────────────────────────────
    // 3. Last.fm → YouTube 연계 테스트
    // ──────────────────────────────────────────────
    @Test
    @DisplayName("Last.fm 곡 조회 후 YouTube URL 획득까지 전체 흐름")
    void lastFm_to_youtube_flow() {
        List<String> tracks = lastFmService.pickTrackPerGenre(
                List.of("indie", "alternative"),
                List.of("melancholic", "dreamy")
        );
        log.info("Last.fm 곡: {}", tracks);
        assertThat(tracks).isNotEmpty();

        for (String track : tracks) {
            if (track == null) continue;
            YouTubeService.VideoResult result = youTubeService.getVideo(track);
            log.info("track={}, videoUrl={}, videoId={}",
                    track,
                    result != null ? result.getVideoUrl() : null,
                    result != null ? result.getVideoId() : null);
            if (result != null) {
                assertThat(result.getVideoUrl()).startsWith("https://www.youtube.com/watch?v=");
                assertThat(result.getVideoId()).isNotBlank();
            }
        }
    }

    // ──────────────────────────────────────────────
    // 4. 전체 흐름 통합 테스트 (실제 Claude API 호출)
    // ──────────────────────────────────────────────
    @Test
    @DisplayName("전체 흐름 - Claude → Last.fm → YouTube")
    void fullFlow_analyze() throws Exception {
        FortuneRequest request = buildTestRequest();

        // 첫 요청 — PENDING 반환
        FortuneResponse pending = fortuneService.startAnalysis(request);
        log.info("첫 응답 cacheSource: {}", pending.getCacheSource());
        assertThat(pending.getCacheSource()).isEqualTo("PENDING");
        assertThat(pending.getHash()).isNotNull();

        // 비동기 분석 완료 대기 (Claude 응답 최대 60초)
        FortuneResponse result = null;
        for (int i = 0; i < 60; i++) {
            TimeUnit.SECONDS.sleep(1);
            FortuneResponse poll = fortuneService.startAnalysis(request);
            if (!"PENDING".equals(poll.getCacheSource())) {
                result = poll;
                break;
            }
            log.info("대기 중... {}초", i + 1);
        }

        assertThat(result).isNotNull();
        log.info("cacheSource: {}", result.getCacheSource());
        log.info("tracks: {}", result.getTracks());

        // FortuneResult 검증
        assertThat(result.getResult()).isNotNull();
        assertThat(result.getResult().getColor().getHex()).isNotNull();
        assertThat(result.getResult().getMusic()).isNotNull();
        assertThat(result.getResult().getMusic().getGenres()).isNotEmpty();
        result.getResult().getMusic().getGenres().forEach(genre -> {
            assertThat(genre.getMoodEn()).isNotBlank();
            assertThat(genre.getMoodKo()).isNotBlank();
        });

        // tracks 검증
        assertThat(result.getTracks()).isNotEmpty();
        result.getTracks().forEach(item ->
                log.info("track={}, videoUrl={}, videoId={}",
                        item.getTrack(), item.getVideoUrl(), item.getVideoId())
        );

        // 응답 전체 출력
        log.info("전체 응답:\n{}", objectMapper.writerWithDefaultPrettyPrinter()
                .writeValueAsString(result));
    }

    @Test
    @DisplayName("두 번째 요청 - Redis 캐시 히트 검증")
    void secondRequest_redisCacheHit() throws Exception {
        FortuneRequest request = buildTestRequest();

        // 첫 요청으로 캐시 적재 (이미 fullFlow 테스트 후라면 바로 히트)
        FortuneResponse first = fortuneService.startAnalysis(request);
        if ("PENDING".equals(first.getCacheSource())) {
            // 아직 분석 안 됐으면 대기
            TimeUnit.SECONDS.sleep(30);
        }

        FortuneResponse second = fortuneService.startAnalysis(request);
        log.info("두 번째 요청 cacheSource: {}", second.getCacheSource());
        assertThat(second.getCacheSource()).isEqualTo("REDIS");
        assertThat(second.getTracks()).isNotEmpty();
        assertThat(second.getTracks()).anyMatch(item -> item.getVideoUrl() != null);
        assertThat(second.getTracks()).anyMatch(item -> item.getVideoId() != null);
    }

    // ──────────────────────────────────────────────
    // 테스트용 요청 데이터
    // ──────────────────────────────────────────────
    private FortuneRequest buildTestRequest() throws Exception {
        String json = """
                {
                  "user": {
                    "birthDate": "2001-01-20",
                    "birthHour": 12,
                    "birthMinute": 10,
                    "gender": "F",
                    "birthPlace": {
                      "latitude": 37.57,
                      "longitude": 126.98
                    }
                  },
                  "astroData": {
                    "saju": "四柱八字 (女)\\n─────\\n       時柱    日柱    月柱    年柱\\n─────\\n십신   正官    本元    偏官    正印\\n천간     戊      癸      己      庚\\n지지     午      未      丑      辰\\n십신   偏財    偏官    偏官    正官\\n─────\\n운성    絶      墓     冠帶     養 \\n공망                       \\n장간  丙己丁  丁乙己  癸辛己  乙癸戊\\n공망: 申酉\\n\\n八字關係\\n─────\\n時-日: 戊癸合火, 午未合火\\n時-月: 午丑害, 午丑怨嗔, 午丑鬼門\\n日-月: 未丑沖, 未丑刑(無禮)\\n月-年: 丑辰破\\n\\n神殺\\n─────\\n천덕귀인(年柱) · 월덕귀인(年柱)\\n\\n坐法 (장간 → 운성)\\n─────\\n時柱: 丙(正財·衰坐) 己(偏官·冠帶坐) 丁(偏財·冠帶坐)\\n日柱: 丁(偏財·冠帶坐) 乙(食神·養坐) 己(偏官·冠帶坐)\\n月柱: 癸(比肩·墓坐) 辛(偏印·衰坐) 己(偏官·冠帶坐)\\n年柱: 乙(食神·養坐) 癸(比肩·墓坐) 戊(正官·衰坐)\\n\\n引從法 (누락 십성의 양간 인종)\\n─────\\n壬 比劫 → 養從 · 庚 印星 → 冠帶從\\n\\n大運\\n─────\\n 1運 ( 5세)  正官  戊子  比肩  (2006年)\\n 2運 (15세)  偏財  丁亥  劫財  (2016年)\\n 3運 (25세)  正財  丙戌  正官  (2026年)\\n 4運 (35세)  食神  乙酉  偏印  (2036年) 空\\n 5運 (45세)  傷官  甲申  正印  (2046年) 空\\n 6運 (55세)  比肩  癸未  偏官  (2056年)\\n 7運 (65세)  劫財  壬午  偏財  (2066年)\\n 8運 (75세)  偏印  辛巳  正財  (2076年)\\n 9運 (85세)  正印  庚辰  正官  (2086年)\\n10運 (95세)  偏官  己卯  食神  (2096年)",
                    "ziwei": "紫微斗數 命盤 (女)\\n═════\\n\\n年柱: 庚辰\\n命宮: 癸未\\n身宮: 命宮 (未)\\n五行局: 木三局\\n大限起始: 3歲\\n\\n十二宮\\n─────\\n命宮·身 癸未  天府 旺\\n          吉: 天鉞 | 煞: 陀羅\\n兄弟   壬午  太陽 旺 化祿\\n夫妻   辛巳  武曲 利 化權, 破軍 廟\\n          煞: 地空 地劫\\n子女   庚辰  天同 陷 化忌\\n          吉: 文昌 | 煞: 鈴星\\n財帛   己卯  (空宮)\\n          吉: 左輔\\n疾厄   戊寅  (空宮)\\n          吉: 天馬\\n遷移   己丑  廉貞 廟, 七殺 廟\\n          吉: 天魁\\n交友   戊子  天梁 廟\\n官祿   丁亥  天相 廟\\n          吉: 右弼\\n田宅   丙戌  巨門 陷\\n          吉: 文曲\\n福德   乙酉  紫微 利, 貪狼 陷\\n          煞: 擎羊\\n父母   甲申  天機 旺, 太陰 得 化科\\n          吉: 祿存 | 煞: 火星\\n\\n四化\\n─────\\n化祿: 太陽 在 兄弟\\n化權: 武曲 在 夫妻\\n化科: 太陰 在 父母\\n化忌: 天同 在 子女\\n\\n大限\\n─────\\n  3- 12歲  命宮  癸未  天府\\n 13- 22歲  兄弟  壬午  太陽\\n 23- 32歲  夫妻  辛巳  武曲 破軍\\n 33- 42歲  子女  庚辰  天同\\n 43- 52歲  財帛  己卯  (空宮)\\n 53- 62歲  疾厄  戊寅  (空宮)\\n 63- 72歲  遷移  己丑  廉貞 七殺\\n 73- 82歲  交友  戊子  天梁\\n 83- 92歲  官祿  丁亥  天相\\n 93-102歲  田宅  丙戌  巨門\\n103-112歲  福德  乙酉  紫微 貪狼\\n113-122歲  父母  甲申  天機 太陰",
                    "natal": "Natal Chart\\n═════\\n\\nAngles\\n─────\\nASC  ♉ Taurus 8°46'\\nMC  ♑ Capricorn 23°47'\\n\\nPlanets\\n─────\\n☉ Sun        ♒ Aquarius     0°07'       X\\n☽ Moon       ♐ Sagittarius  12°02'    VIII\\n☿ Mercury    ♒ Aquarius     15°42'      XI\\n♀ Venus      ♓ Pisces       17°11'      XI\\n♂ Mars       ♏ Scorpio      15°57'     VII\\n♃ Jupiter    ♊ Gemini       1°14' R     I\\n♄ Saturn     ♉ Taurus       24°04' R     I\\n♅ Uranus     ♒ Aquarius     19°39'      XI\\n♆ Neptune    ♒ Aquarius     6°02'      XI\\n♇ Pluto      ♐ Sagittarius  14°23'    VIII\\n⚷ Chiron     ♐ Sagittarius  24°34'    VIII\\n☊ North Node ♋ Cancer       14°40' R   III\\n☋ South Node ♑ Capricorn    14°40'      IX\\n⊕ Fortuna    ♓ Pisces       20°41'     XII\\n\\nHouses (Placidus)\\n─────\\n   I  ♉ Taurus       8°46'\\n  II  ♊ Gemini       3°01'\\n III  ♋ Cancer       7°06'\\n  IV  ♋ Cancer       23°47'\\n   V  ♌ Leo          3°47'\\n  VI  ♍ Virgo        20°10'\\n VII  ♏ Scorpio      8°46'\\nVIII  ♐ Sagittarius  3°01'\\n  IX  ♑ Capricorn    7°06'\\n   X  ♑ Capricorn    23°47'\\n  XI  ♒ Aquarius     3°47'\\n XII  ♓ Pisces       20°10'\\n\\nMajor Aspects\\n─────\\n☿ Mercury    □ ♂ Mars       orb 0.2°\\n☉ Sun        △ ♃ Jupiter    orb 1.1°\\n♀ Venus      △ ♂ Mars       orb 1.2°\\n☿ Mercury    ⚹ ♇ Pluto      orb 1.3°\\n♂ Mars       △ ☊ North Node orb 1.3°\\n☽ Moon       ☌ ♇ Pluto      orb 2.4°\\n♀ Venus      △ ☊ North Node orb 2.5°\\n♀ Venus      □ ♇ Pluto      orb 2.8°\\n☽ Moon       ⚹ ☿ Mercury    orb 3.7°\\n♂ Mars       □ ♅ Uranus     orb 3.7°\\n☿ Mercury    ☌ ♅ Uranus     orb 3.9°\\n♄ Saturn     □ ♅ Uranus     orb 4.4°\\n♃ Jupiter    △ ♆ Neptune    orb 4.8°\\n♅ Uranus     ⚹ ⚷ Chiron     orb 4.9°\\n☽ Moon       □ ♀ Venus      orb 5.2°"
                  }
                }
                """;
        return objectMapper.readValue(json, FortuneRequest.class);
    }
}