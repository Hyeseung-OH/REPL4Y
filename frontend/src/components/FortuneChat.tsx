"use client";

import { filterCities, formatCityName, type City } from "@orrery/core/cities";
import { useEffect, useMemo, useRef, useState, type CSSProperties } from "react";
import { PixelPaths, Sticker } from "./PixelArt";
import styles from "./FortuneChat.module.css";
import type { FortuneFormValues, Gender } from "@/lib/astro";
import { getScreenPalette } from "@/lib/fortune-result";
import { BEAD_TEXT, getSprite, type StickerName } from "@/lib/pet-sprites";

type Message = {
  role: "bot" | "user" | "system";
  text: string;
};

type FortuneChatProps = {
  disabled?: boolean;
  status?: string;
  onSubmit: (values: FortuneFormValues) => Promise<void> | void;
};

const QUESTIONS = [
  "양력 생년월일을 알려 주세요.",
  "태어난 시간을 알려 주세요.",
  "성별을 선택해 주세요.",
  "태어난 지역을 입력해 주세요.",
];

const BEADS = Array.from(BEAD_TEXT);
const STICKERS: StickerName[] = ["star", "flower", "heart", "bow"];

// The user's colour is not known yet, so this screen stays grey.
const palette = getScreenPalette("#b9b9bf");
const screenStyle = {
  "--accent": palette.accent,
  "--screen": palette.screen,
  "--ink": palette.ink,
  "--shade": palette.shade,
  "--light": palette.light,
} as CSSProperties;

function isValidDate(year: string, month: string, day: string) {
  if (year.length !== 4 || month.length === 0 || day.length === 0) {
    return false;
  }

  const y = Number(year);
  const m = Number(month);
  const d = Number(day);
  const date = new Date(y, m - 1, d);

  return date.getFullYear() === y && date.getMonth() === m - 1 && date.getDate() === d;
}

function pad2(value: string | number) {
  return String(value).padStart(2, "0");
}

export default function FortuneChat({ disabled, status = "READY", onSubmit }: FortuneChatProps) {
  const [step, setStep] = useState(0);
  const [messages, setMessages] = useState<Message[]>([{ role: "bot", text: QUESTIONS[0] }]);
  const [birthYear, setBirthYear] = useState("");
  const [birthMonth, setBirthMonth] = useState("");
  const [birthDay, setBirthDay] = useState("");
  const [birthHour, setBirthHour] = useState(9);
  const [birthMinute, setBirthMinute] = useState(0);
  const [unknownTime, setUnknownTime] = useState(false);
  const [gender, setGender] = useState<Gender | null>(null);
  const [cityQuery, setCityQuery] = useState("");
  const [selectedCity, setSelectedCity] = useState<City | null>(null);
  const [error, setError] = useState("");
  const bottomRef = useRef<HTMLDivElement>(null);
  const monthRef = useRef<HTMLInputElement>(null);
  const dayRef = useRef<HTMLInputElement>(null);

  const isBusy = Boolean(disabled);
  const birthDate = `${birthYear}-${pad2(birthMonth)}-${pad2(birthDay)}`;
  const suggestions = useMemo(() => {
    if (selectedCity || cityQuery.trim().length === 0) {
      return [];
    }

    return filterCities(cityQuery).slice(0, 6);
  }, [cityQuery, selectedCity]);

  useEffect(() => {
    bottomRef.current?.scrollIntoView({ behavior: "smooth", block: "end" });
  }, [messages, step]);

  const liveStatusMessage = step >= 4 && status === "ERROR" ? "전송 실패" : null;

  function appendAndAdvance(userText: string, nextStep: number) {
    setMessages((current) => [
      ...current,
      { role: "user", text: userText },
      ...(nextStep < QUESTIONS.length ? [{ role: "bot" as const, text: QUESTIONS[nextStep] }] : []),
    ]);
    setStep(nextStep);
    setError("");
  }

  function confirmDate() {
    if (!isValidDate(birthYear, birthMonth, birthDay)) {
      setError("올바른 생년월일을 입력해 주세요.");
      return;
    }

    appendAndAdvance(`${Number(birthYear)}년 ${Number(birthMonth)}월 ${Number(birthDay)}일`, 1);
  }

  function confirmTime() {
    setUnknownTime(false);
    appendAndAdvance(`${pad2(birthHour)}시 ${pad2(birthMinute)}분`, 2);
  }

  function skipTime() {
    setUnknownTime(true);
    appendAndAdvance("태어난 시간 모름", 2);
  }

  function confirmGender(nextGender: Gender) {
    setGender(nextGender);
    appendAndAdvance(nextGender === "M" ? "남성" : "여성", 3);
  }

  async function confirmCity(city: City) {
    if (!gender) {
      setError("성별 선택이 필요합니다.");
      return;
    }

    const cityName = formatCityName(city);
    setSelectedCity(city);
    setCityQuery(cityName);
    setStep(4);
    setMessages((current) => [
      ...current,
      { role: "user", text: cityName },
      { role: "system", text: "차트 계산 중" },
    ]);
    setError("");

    await onSubmit({
      birthDate,
      birthHour: unknownTime ? null : birthHour,
      birthMinute: unknownTime ? null : birthMinute,
      gender,
      city,
    });
  }

  return (
    <section className={styles.overlay} style={screenStyle} aria-label="출생 정보 입력">
      <div className={styles.device}>
        <div className={styles.outline}>
          <div className={styles.shell}>
            <header className={styles.header}>
              <span className={styles.brand}>REPL4Y</span>
              <span className={styles.beads} role="img" aria-label={BEAD_TEXT}>
                {BEADS.map((bead, index) => (
                  <span className={styles.bead} key={`${bead}-${index}`} aria-hidden="true">
                    {bead}
                  </span>
                ))}
              </span>
            </header>

            <div className={styles.bezel}>
              <div className={styles.pearls}>
                <div className={styles.lcd}>
                  <div className={styles.statusBar}>
                    <span>
                      출생 정보 {Math.min(step + 1, QUESTIONS.length)}/{QUESTIONS.length}
                    </span>
                    <span>{status}</span>
                  </div>

                  <div className={styles.history}>
                    {messages.map((message, index) => (
                      <div
                        className={`${styles.bubble} ${styles[message.role]}`}
                        key={`${message.role}-${message.text}-${index}`}
                      >
                        {message.text}
                      </div>
                    ))}
                    {liveStatusMessage && (
                      <div className={`${styles.bubble} ${styles.system}`}>{liveStatusMessage}</div>
                    )}
                    {step >= 4 && status !== "ERROR" && (
                      <div className={styles.waiting}>
                        <svg viewBox="0 4 32 24" shapeRendering="crispEdges" aria-hidden="true">
                          <g className={styles.wobble}>
                            <PixelPaths paths={getSprite("egg")} />
                          </g>
                        </svg>
                        <span>소리 친구를 부르는 중…</span>
                      </div>
                    )}
                    <div ref={bottomRef} />
                  </div>

                  {step < 4 && (
                    <div className={styles.inputArea}>
                      {step === 0 && (
                        <>
                          <div className={styles.row}>
                            <div className={styles.dateGrid}>
                              <input
                                className={styles.input}
                                disabled={isBusy}
                                inputMode="numeric"
                                maxLength={4}
                                onChange={(event) => {
                                  const value = event.target.value.replace(/\D/g, "").slice(0, 4);
                                  setBirthYear(value);
                                  setError("");
                                  if (value.length === 4) {
                                    monthRef.current?.focus();
                                  }
                                }}
                                placeholder="1995"
                                value={birthYear}
                              />
                              <input
                                className={styles.input}
                                disabled={isBusy}
                                inputMode="numeric"
                                maxLength={2}
                                onChange={(event) => {
                                  const value = event.target.value.replace(/\D/g, "").slice(0, 2);
                                  setBirthMonth(value);
                                  setError("");
                                  if (value.length === 2) {
                                    dayRef.current?.focus();
                                  }
                                }}
                                placeholder="03"
                                ref={monthRef}
                                value={birthMonth}
                              />
                              <input
                                className={styles.input}
                                disabled={isBusy}
                                inputMode="numeric"
                                maxLength={2}
                                onChange={(event) => {
                                  setBirthDay(event.target.value.replace(/\D/g, "").slice(0, 2));
                                  setError("");
                                }}
                                placeholder="15"
                                ref={dayRef}
                                value={birthDay}
                              />
                            </div>
                            <button className={styles.button} disabled={isBusy} onClick={confirmDate} type="button">
                              확인
                            </button>
                          </div>
                          {error && <p className={styles.error}>{error}</p>}
                        </>
                      )}

                      {step === 1 && (
                        <div className={styles.row}>
                          <button
                            className={`${styles.button} ${styles.ghostButton}`}
                            disabled={isBusy}
                            onClick={skipTime}
                            type="button"
                          >
                            시간 모름
                          </button>
                          <select
                            className={styles.select}
                            disabled={isBusy}
                            onChange={(event) => setBirthHour(Number(event.target.value))}
                            value={birthHour}
                          >
                            {Array.from({ length: 24 }, (_, hour) => (
                              <option key={hour} value={hour}>
                                {pad2(hour)}시
                              </option>
                            ))}
                          </select>
                          <select
                            className={styles.select}
                            disabled={isBusy}
                            onChange={(event) => setBirthMinute(Number(event.target.value))}
                            value={birthMinute}
                          >
                            {Array.from({ length: 60 }, (_, minute) => (
                              <option key={minute} value={minute}>
                                {pad2(minute)}분
                              </option>
                            ))}
                          </select>
                          <button className={styles.button} disabled={isBusy} onClick={confirmTime} type="button">
                            확인
                          </button>
                        </div>
                      )}

                      {step === 2 && (
                        <div className={styles.choiceGrid}>
                          <button
                            className={styles.button}
                            disabled={isBusy}
                            onClick={() => confirmGender("F")}
                            type="button"
                          >
                            여성
                          </button>
                          <button
                            className={styles.button}
                            disabled={isBusy}
                            onClick={() => confirmGender("M")}
                            type="button"
                          >
                            남성
                          </button>
                        </div>
                      )}

                      {step === 3 && (
                        <>
                          {suggestions.length > 0 && (
                            <div className={styles.suggestions}>
                              {suggestions.map((city) => (
                                <button
                                  className={styles.suggestion}
                                  key={`${city.name}-${city.lat}-${city.lon}`}
                                  onMouseDown={(event) => {
                                    event.preventDefault();
                                    void confirmCity(city);
                                  }}
                                  type="button"
                                >
                                  {formatCityName(city)}
                                </button>
                              ))}
                            </div>
                          )}
                          <input
                            className={styles.input}
                            disabled={isBusy}
                            onBlur={() => {
                              if (!selectedCity) {
                                setError("검색 결과에서 태어난 지역을 선택해 주세요.");
                              }
                            }}
                            onChange={(event) => {
                              setCityQuery(event.target.value);
                              setSelectedCity(null);
                              setError("");
                            }}
                            placeholder="서울, 부산, Tokyo..."
                            value={cityQuery}
                          />
                          {error && <p className={styles.error}>{error}</p>}
                        </>
                      )}
                    </div>
                  )}
                </div>
              </div>
            </div>
          </div>
        </div>

        {STICKERS.map((name) => (
          <Sticker name={name} className={`${styles.sticker} ${styles[name]}`} key={name} />
        ))}
      </div>
    </section>
  );
}
