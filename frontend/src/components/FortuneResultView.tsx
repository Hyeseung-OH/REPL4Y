"use client";

import Link from "next/link";
import { useEffect, useState, useSyncExternalStore, type CSSProperties } from "react";
import {
  getScreenPalette,
  isHexColor,
  normalizeFortunePayload,
  type FortuneGenre,
  type FortuneResultPayload,
} from "@/lib/fortune-result";
import { getSprite, getSticker, PET_NAMES, pickPet, type SpritePaths, type StickerName } from "@/lib/pet-sprites";
import { saveShareCard, type ShareTrack } from "@/lib/share-card";
import styles from "./FortuneResultView.module.css";

const STORAGE_KEY = "repl4y_fortune_response";
const HATCHED_STORAGE_KEY = "repl4y_hatched_tracks";
const HATCHED_LIMIT = 60;
const DEFAULT_ACCENT = "#2E6B4F";
const BEADS = ["P", "O", "C", "K", "E", "T"];
const STICKERS: StickerName[] = ["star", "flower", "heart", "bow"];
const GENRE_LABELS: Record<string, string> = {
  acoustic: "어쿠스틱",
  alternative: "얼터너티브",
  ambient: "앰비언트",
  blues: "블루스",
  classical: "클래식",
  dance: "댄스",
  "dream pop": "드림 팝",
  electronic: "일렉트로닉",
  folk: "포크",
  hiphop: "힙합",
  "hip-hop": "힙합",
  indie: "인디",
  jazz: "재즈",
  kpop: "케이팝",
  "k-pop": "케이팝",
  pop: "팝",
  rnb: "알앤비",
  "r&b": "알앤비",
  rock: "록",
  soul: "소울",
};
const MOOD_LABELS: Record<string, string> = {
  atmospheric: "분위기 있는",
  bright: "밝은",
  calm: "차분한",
  dreamy: "몽환적인",
  energetic: "에너지 있는",
  happy: "행복한",
  introspective: "내면적인",
  melancholy: "멜랑콜리",
  nostalgic: "향수를 부르는",
  romantic: "로맨틱한",
  sad: "슬픈",
  warm: "따뜻한",
};

type HatchPhase = "egg" | "crack" | "burst" | "done";

type FortuneTrackItem = NonNullable<FortuneResultPayload["tracks"]>[number];

type Entry = ShareTrack & {
  id: string;
  description?: string;
  videoUrl?: string;
};

let cachedPayloadRaw: string | null | undefined;
let cachedPayloadSnapshot: FortuneResultPayload | null = null;

function readStoredPayload() {
  const raw = window.sessionStorage.getItem(STORAGE_KEY);

  if (raw === cachedPayloadRaw) {
    return cachedPayloadSnapshot;
  }

  cachedPayloadRaw = raw;

  if (!raw) {
    cachedPayloadSnapshot = null;
    return null;
  }

  try {
    cachedPayloadSnapshot = normalizeFortunePayload(JSON.parse(raw));
    return cachedPayloadSnapshot;
  } catch {
    cachedPayloadSnapshot = null;
    return null;
  }
}

function subscribeStoredPayload(onStoreChange: () => void) {
  const timeoutId = window.setTimeout(onStoreChange, 0);

  window.addEventListener("storage", onStoreChange);

  return () => {
    window.clearTimeout(timeoutId);
    window.removeEventListener("storage", onStoreChange);
  };
}

function readHatched(): string[] {
  if (typeof window === "undefined") {
    return [];
  }

  try {
    const saved: unknown = JSON.parse(window.localStorage.getItem(HATCHED_STORAGE_KEY) ?? "[]");
    return Array.isArray(saved) ? saved.filter((id): id is string => typeof id === "string") : [];
  } catch {
    return [];
  }
}

function writeHatched(ids: string[]) {
  try {
    window.localStorage.setItem(HATCHED_STORAGE_KEY, JSON.stringify(ids));
  } catch {
    // Storage can be unavailable (private mode); the egg simply hatches again next visit.
  }
}

function splitFallbackTrack(track?: string) {
  if (!track) {
    return { title: "", artist: "" };
  }

  const [artist, ...titleParts] = track.split(" - ");

  if (!titleParts.length) {
    return { title: track, artist: "" };
  }

  return { title: titleParts.join(" - "), artist };
}

function getDisplayLabel(value: string | undefined, labels: Record<string, string>) {
  if (!value) {
    return null;
  }

  return labels[value.trim().toLowerCase()] ?? value;
}

function getEntries(payload: FortuneResultPayload, accent: string): Entry[] {
  // tracks[i] belongs to genres[i], so pair them before dropping unnamed genres.
  const paired = (payload.result?.music?.genres ?? [])
    .map((genre, position) => ({ genre, track: payload.tracks?.[position] }))
    .filter(({ genre }) => genre?.en || genre?.ko);
  const pairs: Array<{ genre: FortuneGenre; track?: FortuneTrackItem }> = paired.length
    ? paired
    : [{ genre: {}, track: payload.tracks?.[0] }];

  return pairs.map(({ genre, track: indexedTrack }, index) => {
    const { title, artist } = splitFallbackTrack(indexedTrack?.track);
    const videoId = indexedTrack?.videoId;

    return {
      // Identifies this track of this result, so a new result starts from an egg again.
      id: [accent, index, genre.en ?? genre.ko, indexedTrack?.track].join("|"),
      pet: pickPet(genre.moodEn, genre.moodKo),
      genre: genre.ko?.trim() || getDisplayLabel(genre.en, GENRE_LABELS) || "음악",
      mood: genre.moodKo?.trim() || getDisplayLabel(genre.moodEn, MOOD_LABELS) || "",
      description: genre.description?.trim(),
      title: title || "추천 곡을 찾지 못했어요",
      artist,
      videoUrl: indexedTrack?.videoUrl ?? (videoId ? `https://www.youtube.com/watch?v=${videoId}` : undefined),
    };
  });
}

function getToday() {
  const now = new Date();
  const pad = (value: number) => String(value).padStart(2, "0");

  return `${now.getFullYear()}.${pad(now.getMonth() + 1)}.${pad(now.getDate())}`;
}

function PixelPaths({ paths }: { paths: SpritePaths }) {
  return (
    <>
      <path className={styles.toneShade} d={paths.S} />
      <path className={styles.toneLight} d={paths.L} />
      <path className={styles.toneAccent} d={paths.A} />
      <path className={styles.toneInk} d={paths.I} />
    </>
  );
}

function Sticker({ name, className }: { name: StickerName; className: string }) {
  const paths = getSticker(name);

  return (
    <svg className={`${styles.sticker} ${className}`} viewBox="0 0 15 15" shapeRendering="crispEdges" aria-hidden="true">
      <path fill="#fff" d={paths.L} />
      <path className={styles.stickerFill} d={paths.A} />
      <path fill="#17171a" d={paths.I} />
    </svg>
  );
}

function ArrowIcon({ direction }: { direction: "previous" | "next" }) {
  return (
    <svg className={styles.arrow} viewBox="0 0 5 7" shapeRendering="crispEdges" aria-hidden="true">
      <path
        d={
          direction === "previous"
            ? "M4 0h1v7H4zM3 1h1v5H3zM2 2h1v3H2zM1 3h1v1H1z"
            : "M0 0h1v7H0zM1 1h1v5H1zM2 2h1v3H2zM3 3h1v1H3z"
        }
      />
    </svg>
  );
}

export default function FortuneResultView() {
  // undefined while rendering on the server, null when there is no stored result.
  const payload = useSyncExternalStore(subscribeStoredPayload, readStoredPayload, () => undefined);
  const [selectedIndex, setSelectedIndex] = useState(0);
  const [hatched, setHatched] = useState(readHatched);
  const [stage, setStage] = useState<{ id: string; phase: HatchPhase } | null>(null);
  const [saveState, setSaveState] = useState<"idle" | "saving" | "error">("idle");

  const result = payload?.result;
  const accent = isHexColor(result?.color?.hex) ? result.color.hex : DEFAULT_ACCENT;
  const entries = payload && result ? getEntries(payload, accent) : [];
  const activeIndex = Math.min(selectedIndex, Math.max(entries.length - 1, 0));
  const entry = entries[activeIndex];
  const entryId = entry?.id;
  const isHatched = entryId ? hatched.includes(entryId) : false;

  useEffect(() => {
    if (!entryId || isHatched) {
      return;
    }

    const reducedMotion = window.matchMedia("(prefers-reduced-motion: reduce)").matches;
    const finish = () => {
      setHatched((current) => {
        const next = [...current.filter((id) => id !== entryId), entryId].slice(-HATCHED_LIMIT);
        writeHatched(next);
        return next;
      });
    };
    const timers = reducedMotion
      ? [window.setTimeout(finish, 0)]
      : [
          window.setTimeout(() => setStage({ id: entryId, phase: "crack" }), 1000),
          window.setTimeout(() => setStage({ id: entryId, phase: "burst" }), 1600),
          window.setTimeout(finish, 1900),
        ];

    return () => timers.forEach((timer) => window.clearTimeout(timer));
  }, [entryId, isHatched]);

  if (payload === undefined) {
    return <main className={styles.page} />;
  }

  if (!entry) {
    return (
      <main className={`${styles.page} ${styles.emptyPage}`}>
        <p>결과 데이터가 없습니다.</p>
        <Link className={styles.emptyLink} href="/">
          처음으로
        </Link>
      </main>
    );
  }

  const phase: HatchPhase = isHatched ? "done" : stage?.id === entry.id ? stage.phase : "egg";
  const palette = getScreenPalette(accent);
  const pageStyle = {
    "--accent": palette.accent,
    "--screen": palette.screen,
    "--ink": palette.ink,
    "--shade": palette.shade,
    "--light": palette.light,
  } as CSSProperties;
  const today = getToday();
  const petName = PET_NAMES[entry.pet];
  const hasSeveral = entries.length > 1;

  const move = (step: 1 | -1) => {
    setStage(null);
    setSelectedIndex((activeIndex + step + entries.length) % entries.length);
  };

  const save = async () => {
    setSaveState("saving");

    try {
      await saveShareCard({ date: today, palette, tracks: entries.slice(0, 3) });
      setSaveState("idle");
    } catch (error) {
      console.error(error);
      setSaveState("error");
    }
  };

  const links = (
    <>
      <Link className={styles.navButton} href="/">
        다시 하기
      </Link>
      <button className={styles.navButton} type="button" onClick={save} disabled={saveState === "saving"}>
        {saveState === "saving" ? "저장 중…" : "화면 저장하기"}
      </button>
    </>
  );

  return (
    <main className={styles.page} style={pageStyle}>
      <div className={styles.device}>
        <div className={styles.outline}>
          <div className={styles.shell}>
            <header className={styles.header}>
              <span className={styles.brand}>REPL4Y</span>
              <span className={styles.beads} role="img" aria-label="POCKET">
                {BEADS.map((bead, index) => (
                  <span className={styles.bead} key={`${bead}-${index}`} aria-hidden="true">
                    {bead}
                  </span>
                ))}
              </span>
            </header>

            <div className={styles.bezel}>
              <div className={styles.pearls}>
                <div className={styles.lcd} data-phase={phase} aria-live="polite">
                  <div className={styles.status}>
                    <span>{today}</span>
                    <span className={styles.counter}>
                      {entries.map((item, index) => (
                        <span
                          className={`${styles.dot} ${index === activeIndex ? styles.dotActive : ""}`}
                          key={item.id}
                          aria-hidden="true"
                        />
                      ))}
                      <span>
                        {String(activeIndex + 1).padStart(2, "0")}/{String(entries.length).padStart(2, "0")}
                      </span>
                    </span>
                  </div>

                  <div className={styles.content}>
                    <div className={styles.petColumn}>
                      <svg
                        className={styles.pet}
                        viewBox="0 -2 32 32"
                        shapeRendering="crispEdges"
                        role="img"
                        aria-label={phase === "done" ? petName : "부화 중인 알"}
                      >
                        {phase === "done" ? (
                          <g className={styles.bob}>
                            <g className={styles.frameA}>
                              <PixelPaths paths={getSprite(entry.pet, 0)} />
                            </g>
                            <g className={styles.frameB}>
                              <PixelPaths paths={getSprite(entry.pet, 1)} />
                            </g>
                          </g>
                        ) : (
                          <g className={phase === "burst" ? undefined : styles.wobble}>
                            <PixelPaths paths={getSprite(phase)} />
                          </g>
                        )}
                      </svg>
                      {phase === "done" ? null : <p className={styles.hatchNote}>소리 친구가 깨어나는 중…</p>}
                    </div>

                    {phase === "done" ? (
                      <div className={styles.info}>
                        <div className={styles.heading}>
                          {entry.mood ? <span className={styles.mood}>{entry.mood}</span> : null}
                          <h1 className={styles.genre}>{entry.genre}</h1>
                        </div>
                        <div className={styles.track}>
                          <span className={styles.trackTitle}>{entry.title}</span>
                          {entry.artist ? <span className={styles.trackArtist}>{entry.artist}</span> : null}
                        </div>
                        {entry.description ? (
                          // Keyed so each track's description starts scrolled to the top.
                          <p className={styles.description} key={entry.id} tabIndex={0}>
                            {entry.description}
                          </p>
                        ) : null}
                      </div>
                    ) : null}
                  </div>
                </div>
              </div>
            </div>

            <div className={styles.controls}>
              <button
                className={`${styles.key} ${styles.previousKey}`}
                type="button"
                onClick={() => move(-1)}
                disabled={!hasSeveral}
                aria-label="이전 곡"
              >
                <ArrowIcon direction="previous" />
              </button>
              {entry.videoUrl ? (
                <a className={`${styles.key} ${styles.listenKey}`} href={entry.videoUrl} target="_blank" rel="noreferrer">
                  YouTube 듣기
                </a>
              ) : (
                <button className={`${styles.key} ${styles.listenKey}`} type="button" disabled>
                  영상 없음
                </button>
              )}
              <button
                className={`${styles.key} ${styles.nextKey}`}
                type="button"
                onClick={() => move(1)}
                disabled={!hasSeveral}
                aria-label="다음 곡"
              >
                <ArrowIcon direction="next" />
              </button>
            </div>

            <div className={styles.speaker} aria-hidden="true">
              {[0, 1, 2, 3, 4].map((heart) => (
                <svg key={heart} viewBox="0 0 8 7" shapeRendering="crispEdges">
                  <path d="M1 0h2v1h2V0h2v1h1v3H7v1H6v1H5v1H3V6H2V5H1V4H0V1h1z" />
                </svg>
              ))}
            </div>

            <nav className={styles.shellNav}>{links}</nav>
          </div>
        </div>

        {STICKERS.map((name) => (
          <Sticker name={name} className={styles[name]} key={name} />
        ))}
        <div className={styles.charm} aria-hidden="true">
          {[0, 1, 2, 3, 4, 5].map((bead) => (
            <span key={bead} />
          ))}
          <Sticker name="star" className={styles.charmStar} />
        </div>
      </div>

      <nav className={styles.pageNav}>{links}</nav>
      {saveState === "error" ? (
        <p className={styles.saveError} role="alert">
          이미지를 저장하지 못했어요. 다시 눌러 주세요.
        </p>
      ) : null}
    </main>
  );
}
