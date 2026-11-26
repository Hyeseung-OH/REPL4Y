// Draws the share image (1080x1920) on a canvas and downloads it as a PNG.

import type { ScreenPalette } from "./fortune-result";
import { BEAD_TEXT, getSprite, getSticker, type PetKey, type SpritePaths, type StickerName } from "./pet-sprites";

export type ShareTrack = {
  pet: PetKey;
  mood: string;
  genre: string;
  title: string;
  artist: string;
};

type ShareCard = {
  date: string;
  palette: ScreenPalette;
  tracks: ShareTrack[];
};

const WIDTH = 540;
const HEIGHT = 960;
const SCALE = 2;
const OUTLINE = "#17171a";
const PIXEL_FONT = "Galmuri";
const BRAND_FONT = "KiwiSoda";

// A rectangle with stepped pixel corners.
function pixelRect(
  ctx: CanvasRenderingContext2D,
  x: number,
  y: number,
  width: number,
  height: number,
  step: number,
  color: string,
) {
  ctx.fillStyle = color;
  ctx.fillRect(x + step * 2, y, width - step * 4, height);
  ctx.fillRect(x + step, y + step, width - step * 2, height - step * 2);
  ctx.fillRect(x, y + step * 2, width, height - step * 4);
}

function drawPaths(
  ctx: CanvasRenderingContext2D,
  paths: SpritePaths,
  colors: SpritePaths,
  x: number,
  y: number,
  cell: number,
) {
  ctx.save();
  ctx.translate(x, y);
  ctx.scale(cell, cell);
  (["S", "L", "A", "I"] as const).forEach((tone) => {
    ctx.fillStyle = colors[tone];
    ctx.fill(new Path2D(paths[tone]));
  });
  ctx.restore();
}

function drawSticker(
  ctx: CanvasRenderingContext2D,
  name: StickerName,
  fill: string,
  x: number,
  y: number,
  size: number,
) {
  drawPaths(ctx, getSticker(name), { S: fill, L: "#ffffff", A: fill, I: OUTLINE }, x, y, size / 15);
}

// Breaks text to the given width, preferring spaces, and ends with an ellipsis when it does not fit.
function wrapText(ctx: CanvasRenderingContext2D, text: string, maxWidth: number, maxLines: number) {
  const lines: string[] = [];
  let rest = text.trim();

  while (rest && lines.length < maxLines) {
    let end = rest.length;

    while (end > 1 && ctx.measureText(rest.slice(0, end)).width > maxWidth) {
      end -= 1;
    }

    if (end < rest.length) {
      const space = rest.lastIndexOf(" ", end);
      if (space > 0) end = space;
    }

    lines.push(rest.slice(0, end).trim());
    rest = rest.slice(end).trim();
  }

  if (rest) {
    let last = lines[lines.length - 1];

    while (last && ctx.measureText(`${last}…`).width > maxWidth) {
      last = last.slice(0, -1);
    }

    lines[lines.length - 1] = `${last}…`;
  }

  return lines;
}

function drawBody(ctx: CanvasRenderingContext2D) {
  ctx.fillStyle = "#141316";
  ctx.fillRect(0, 0, WIDTH, HEIGHT);

  pixelRect(ctx, 24, 24, 492, 880, 4, OUTLINE);
  pixelRect(ctx, 28, 28, 484, 868, 4, "#d6d6da");

  ctx.fillStyle = "rgba(255, 255, 255, 0.42)";
  for (let y = 36; y < 888; y += 11) {
    for (let x = 36; x < 504; x += 11) {
      if (((x - 36) / 11 + (y - 36) / 11) % 2 === 0) ctx.fillRect(x, y, 11, 11);
    }
  }

  // Brand tag
  ctx.save();
  ctx.translate(131, 68);
  ctx.rotate((-4 * Math.PI) / 180);
  ctx.fillStyle = OUTLINE;
  ctx.fillRect(-79, -20, 166, 48);
  ctx.fillRect(-83, -24, 166, 48);
  ctx.fillStyle = "#ffffff";
  ctx.fillRect(-80, -21, 160, 42);
  ctx.fillStyle = OUTLINE;
  ctx.font = `40px ${BRAND_FONT}`;
  ctx.textAlign = "center";
  ctx.fillText("REPL4Y", 0, 2);
  ctx.restore();

  // Letter beads
  const beadColors = ["#ffffff", "#b9b9bf", "#9c9ca4"];
  ctx.textAlign = "center";
  ctx.font = `700 18px ${PIXEL_FONT}`;
  const letters = Array.from(BEAD_TEXT);
  // The row ends at the same right edge whatever the number of beads.
  const left = 492 - letters.length * 31;
  letters.forEach((letter, index) => {
    const x = left + index * 31;
    const y = index % 2 ? 57 : 51;
    pixelRect(ctx, x, y, 28, 28, 3, OUTLINE);
    pixelRect(ctx, x + 3, y + 3, 22, 22, 2, beadColors[index % 3]);
    ctx.fillStyle = OUTLINE;
    ctx.fillText(letter, x + 14, y + 15);
  });

  // Pearl bezel
  pixelRect(ctx, 48, 104, 444, 772, 4, OUTLINE);
  ctx.fillStyle = "#2b2b30";
  ctx.fillRect(52, 108, 436, 764);

  const pearl = (x: number, y: number) => {
    ctx.fillStyle = OUTLINE;
    ctx.beginPath();
    ctx.arc(x, y, 5, 0, Math.PI * 2);
    ctx.fill();
    ctx.fillStyle = "#ffffff";
    ctx.beginPath();
    ctx.arc(x, y, 3.5, 0, Math.PI * 2);
    ctx.fill();
  };

  for (let index = 0; index <= 30; index += 1) {
    const x = 59 + (index * 422) / 30;
    pearl(x, 115);
    pearl(x, 865);
  }
  for (let index = 1; index < 54; index += 1) {
    const y = 115 + (index * 750) / 54;
    pearl(59, y);
    pearl(481, y);
  }
}

function drawScreen(ctx: CanvasRenderingContext2D, { date, palette, tracks }: ShareCard) {
  ctx.fillStyle = OUTLINE;
  ctx.fillRect(66, 122, 408, 736);
  ctx.fillStyle = palette.screen;
  ctx.fillRect(69, 125, 402, 730);
  ctx.fillStyle = "rgba(255, 255, 255, 0.28)";
  for (let y = 125; y < 855; y += 4) ctx.fillRect(69, y, 402, 1);

  ctx.fillStyle = palette.ink;
  ctx.font = `18px ${PIXEL_FONT}`;
  ctx.textAlign = "left";
  ctx.fillText(date, 85, 150);
  ctx.textAlign = "right";
  ctx.fillText(`나의 소리 친구 ${tracks.length}`, 455, 150);

  const top = 170;
  const rowHeight = (843 - top) / Math.max(tracks.length, 1);
  const spriteColors: SpritePaths = { S: palette.shade, L: palette.light, A: palette.accent, I: palette.ink };

  tracks.forEach((track, index) => {
    const rowTop = top + index * rowHeight;
    const middle = rowTop + rowHeight / 2;

    ctx.fillStyle = palette.ink;
    for (let x = 85; x < 455; x += 9) ctx.fillRect(x, rowTop, 5, 3);

    // 5px per sprite pixel; the sprite grid starts one row above zero.
    drawPaths(ctx, getSprite(track.pet), spriteColors, 80, middle - 75, 5);

    ctx.fillStyle = palette.ink;
    ctx.textAlign = "left";
    const x = 252;
    const textWidth = 205;

    ctx.font = `700 36px ${PIXEL_FONT}`;
    const genre = wrapText(ctx, track.genre, textWidth, 2);
    ctx.font = `700 18px ${PIXEL_FONT}`;
    const title = wrapText(ctx, track.title, textWidth, 2);
    const blockHeight = 26 + genre.length * 42 + 8 + title.length * 26 + 18;
    let y = middle - blockHeight / 2;
    const line = (text: string, font: string, height: number) => {
      ctx.font = font;
      ctx.fillText(text, x, y + height / 2, textWidth);
      y += height;
    };

    line(track.mood, `18px ${PIXEL_FONT}`, 26);
    genre.forEach((text) => line(text, `700 36px ${PIXEL_FONT}`, 42));
    y += 8;
    title.forEach((text) => line(text, `700 18px ${PIXEL_FONT}`, 26));
    line(track.artist, `12px ${PIXEL_FONT}`, 18);
  });
}

export async function saveShareCard(card: ShareCard) {
  // Canvas text only uses fonts that are already loaded.
  const sample = card.tracks.map((track) => `${track.mood}${track.genre}${track.title}${track.artist}`).join("");
  await Promise.all([
    document.fonts.load(`18px ${PIXEL_FONT}`, `나의 소리 친구 ${sample}`),
    document.fonts.load(`700 18px ${PIXEL_FONT}`, `${BEAD_TEXT} ${sample}`),
    document.fonts.load(`40px ${BRAND_FONT}`, "REPL4Y"),
  ]);

  const canvas = document.createElement("canvas");
  canvas.width = WIDTH * SCALE;
  canvas.height = HEIGHT * SCALE;
  const ctx = canvas.getContext("2d");

  if (!ctx) {
    throw new Error("Canvas is not supported.");
  }

  ctx.scale(SCALE, SCALE);
  ctx.textBaseline = "middle";
  drawBody(ctx);
  drawScreen(ctx, card);

  drawSticker(ctx, "bow", "#2b2b30", 238, 2, 60);
  drawSticker(ctx, "star", "#9c9ca4", 472, 90, 60);
  drawSticker(ctx, "flower", "#9c9ca4", 6, 620, 52);
  drawSticker(ctx, "heart", "#2b2b30", 466, 856, 52);

  ctx.fillStyle = "#e8e6e1";
  ctx.font = `18px ${PIXEL_FONT}`;
  ctx.textAlign = "center";
  ctx.fillText("네 소리 친구도 깨워 봐 → REPL4Y", WIDTH / 2, 933);

  const blob = await new Promise<Blob | null>((resolve) => canvas.toBlob(resolve, "image/png"));

  if (!blob) {
    throw new Error("The share image could not be created.");
  }

  const url = URL.createObjectURL(blob);
  const link = document.createElement("a");
  link.href = url;
  link.download = `repl4y-${card.date.replaceAll(".", "")}.png`;
  document.body.append(link);
  link.click();
  link.remove();
  window.setTimeout(() => URL.revokeObjectURL(url), 1000);
}
