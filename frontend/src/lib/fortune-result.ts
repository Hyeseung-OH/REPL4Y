export type FortuneTrack = {
  title?: string;
  artist?: string;
  videoUrl?: string;
  videoId?: string;
};

export type FortuneGenre = {
  en?: string;
  ko?: string;
  moodEn?: string;
  moodKo?: string;
  description?: string;
};

export type FortuneResult = {
  color?: {
    hex?: string;
  };
  music?: {
    genres?: FortuneGenre[];
    energyKo?: string;
  };
};

export type FortuneResultPayload = {
  result?: FortuneResult;
  cacheSource?: string;
  hash?: string | null;
  tracks?: Array<{
    track?: string;
    videoUrl?: string;
    videoId?: string;
  }>;
};

type ApiEnvelope = {
  data?: unknown;
  result?: unknown;
};

export function isHexColor(value: unknown): value is string {
  return typeof value === "string" && /^#[0-9a-f]{6}$/i.test(value);
}

export function normalizeFortunePayload(value: unknown): FortuneResultPayload | null {
  if (!value || typeof value !== "object") {
    return null;
  }

  const envelope = value as ApiEnvelope;
  const candidate = envelope.result ? value : envelope.data;

  if (!candidate || typeof candidate !== "object") {
    return null;
  }

  const payload = candidate as FortuneResultPayload;

  return payload.result ? payload : null;
}

export function hexToRgb(hex: string) {
  const normalized = hex.replace("#", "");
  const value = Number.parseInt(normalized, 16);

  return {
    r: (value >> 16) & 255,
    g: (value >> 8) & 255,
    b: value & 255,
  };
}

// The LCD is drawn with four tones derived from the user's colour.
export function getScreenPalette(hex: string) {
  const { r, g, b } = hexToRgb(hex);
  const mix = (target: number, amount: number) =>
    `#${[r, g, b]
      .map((channel) => Math.round(channel + (target - channel) * amount).toString(16).padStart(2, "0"))
      .join("")}`;

  return {
    accent: hex,
    screen: mix(255, 0.5),
    ink: mix(0, 0.78),
    // Lighter than the screen, so shaded parts of a character stand out from it.
    shade: mix(255, 0.72),
    light: mix(255, 0.93),
  };
}

export type ScreenPalette = ReturnType<typeof getScreenPalette>;
