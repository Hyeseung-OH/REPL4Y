import { getSticker, type SpritePaths, type StickerName } from "@/lib/pet-sprites";

// A sprite's four tones, coloured by the surrounding --ink, --shade, --light and --accent.
export function PixelPaths({ paths }: { paths: SpritePaths }) {
  return (
    <>
      <path fill="var(--shade)" d={paths.S} />
      <path fill="var(--light)" d={paths.L} />
      <path fill="var(--accent)" d={paths.A} />
      <path fill="var(--ink)" d={paths.I} />
    </>
  );
}

const STICKER_COLORS: Record<StickerName, string> = {
  star: "#9c9ca4",
  flower: "#9c9ca4",
  heart: "#2b2b30",
  bow: "#2b2b30",
};

export function Sticker({ name, className, color }: { name: StickerName; className: string; color?: string }) {
  const paths = getSticker(name);

  return (
    <svg className={className} viewBox="0 0 15 15" shapeRendering="crispEdges" aria-hidden="true">
      <path fill="#fff" d={paths.L} />
      <path fill={color ?? STICKER_COLORS[name]} d={paths.A} />
      <path fill="#17171a" d={paths.I} />
    </svg>
  );
}
