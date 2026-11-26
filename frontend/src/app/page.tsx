"use client";

import { useCallback, useState } from "react";
import { useRouter } from "next/navigation";
import ImageCascade from "@/components/ImageCascade";
import FortuneChat from "@/components/FortuneChat";
import { Sticker } from "@/components/PixelArt";
import { buildFortuneRequest, type FortuneFormValues } from "@/lib/astro";
import { postFortuneAnalysis } from "@/lib/fortune-api";
import { BEAD_TEXT, type StickerName } from "@/lib/pet-sprites";
import styles from "./page.module.css";

const letters = ["R", "E", "P", "L", "4", "Y", "?"];
const beads = Array.from(BEAD_TEXT);
const stickers: StickerName[] = ["star", "flower", "heart", "bow"];

export default function Home() {
  const router = useRouter();
  const [hasDropped, setHasDropped] = useState(false);
  const [chatVisible, setChatVisible] = useState(false);
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [status, setStatus] = useState("READY");

  const handleDrop = useCallback(() => {
    setHasDropped(true);
  }, []);

  const handleStart = useCallback(() => {
    setChatVisible(true);
  }, []);

  const handleFortuneSubmit = useCallback(async (values: FortuneFormValues) => {
    setIsSubmitting(true);
    setStatus("CALC");

    try {
      const payload = await buildFortuneRequest(values);
      sessionStorage.setItem("repl4y_fortune_request", JSON.stringify(payload));

      const response = await postFortuneAnalysis(payload);
      sessionStorage.setItem("repl4y_fortune_response", JSON.stringify(response));
      setStatus("DONE");
      router.push("/result");
    } catch (error) {
      console.error(error);
      setStatus("ERROR");
    } finally {
      setIsSubmitting(false);
    }
  }, [router]);

  return (
    <main className={styles.landing} aria-label="REPL4Y">
      <div className={`${styles.hint} ${hasDropped ? styles.hintHidden : ""}`}>
        <span className={styles.hintPrimary}>FIND &quot;START&quot;</span>
        <span className={styles.hintSecondary}>MOVE THE COVERS</span>
      </div>
      {hasDropped && !chatVisible && (
        <div className={styles.afterDropCue} aria-hidden="true">
          <p className={styles.afterDropHint}>MOVE THE COVERS</p>
        </div>
      )}
      <p className={styles.signature}>GAZIGAZIGATGAZI</p>
      <span className={styles.beads} role="img" aria-label={BEAD_TEXT}>
        {beads.map((bead, index) => (
          <span className={styles.bead} key={`${bead}-${index}`} aria-hidden="true">
            {bead}
          </span>
        ))}
      </span>
      {stickers.map((name) => (
        // Lighter fills than on the device, so they read on the dark background.
        <Sticker name={name} color="#b9b9bf" className={`${styles.sticker} ${styles[name]}`} key={name} />
      ))}
      <h1 className={styles.wordmark} aria-label="REPL4Y?">
        {letters.map((letter, index) => (
          <span className={styles.letter} key={`${letter}-${index}`}>
            {letter}
          </span>
        ))}
      </h1>
      <ImageCascade onDrop={handleDrop} onStart={handleStart} />
      {chatVisible && (
        <FortuneChat disabled={isSubmitting} onSubmit={handleFortuneSubmit} status={status} />
      )}
    </main>
  );
}
