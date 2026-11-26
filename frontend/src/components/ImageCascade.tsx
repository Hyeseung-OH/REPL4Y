"use client";

import Image from "next/image";
import {
  type CSSProperties,
  useCallback,
  useEffect,
  useRef,
  useState,
} from "react";
import styles from "./ImageCascade.module.css";

type CascadeItem = {
  id: number;
  type: "image" | "start";
  src?: string;
  x: number;
  y: number;
  size: number;
  rotate: number;
  dropX: number;
  startRotate: number;
  zIndex: number;
  delay: number;
  duration: number;
  dragging?: boolean;
  falling?: boolean;
};

const imageStack = [
  "/images/LP_1.png",
  "/images/CD_1.png",
  "/images/TAPE_1.png",
  "/images/CD_2.png",
  "/images/LP_2.png",
  "/images/TAPE_2.png",
  "/images/CD_3.png",
];

const randomBetween = (min: number, max: number) =>
  Math.random() * (max - min) + min;

const shuffle = <T,>(items: T[]) => {
  const shuffled = [...items];

  for (let index = shuffled.length - 1; index > 0; index -= 1) {
    const targetIndex = Math.floor(Math.random() * (index + 1));
    [shuffled[index], shuffled[targetIndex]] = [
      shuffled[targetIndex],
      shuffled[index],
    ];
  }

  return shuffled;
};

type ImageCascadeProps = {
  onDrop?: () => void;
  onStart?: () => void;
};

export default function ImageCascade({ onDrop, onStart }: ImageCascadeProps) {
  const [items, setItems] = useState<CascadeItem[]>([]);
  const nextId = useRef(1);
  const hasDropped = useRef(false);
  const drag = useRef<{ id: number; offsetX: number; offsetY: number } | null>(
    null,
  );

  const dropImages = useCallback(() => {
    if (hasDropped.current) {
      return;
    }

    hasDropped.current = true;
    onDrop?.();

    const width = window.innerWidth;
    const height = window.innerHeight;
    const maxSize = Math.min(width, height) * 0.82;
    const minSize = Math.min(width, height) * 0.54;
    const baseZIndex = nextId.current + 40;

    const shuffledImages = shuffle(imageStack);
    const laneWidth = width / shuffledImages.length;

    const startItem: CascadeItem = {
      id: nextId.current++,
      type: "start",
      x: randomBetween(0.43 * width, 0.57 * width),
      y: randomBetween(0.76 * height, 0.84 * height),
      size: Math.min(width * 0.15, height * 0.15),
      rotate: randomBetween(-10, 10),
      dropX: randomBetween(-width * 0.18, width * 0.18),
      startRotate: randomBetween(-36, 36),
      zIndex: baseZIndex - 8,
      delay: randomBetween(0.02, 0.14),
      duration: randomBetween(0.3, 0.44),
      falling: true,
    };

    const nextItems = shuffledImages.map<CascadeItem>((src, index) => {
      const wideImage = src.includes("TAPE");
      const qualitySensitive =
        src.includes("CD_1") || src.includes("LP_1") || src.includes("LP_2");
      const itemMaxSize = qualitySensitive ? maxSize * 0.74 : maxSize;
      const size = randomBetween(minSize, itemMaxSize);
      const finalSize = Math.min(
        itemMaxSize,
        wideImage ? size * randomBetween(1.08, 1.28) : size,
      );
      const laneStart = laneWidth * index;
      const laneCenter = laneStart + laneWidth / 2;

      return {
        id: nextId.current++,
        type: "image",
        src,
        x: laneCenter + randomBetween(-laneWidth * 0.38, laneWidth * 0.38),
        y: randomBetween(0.66 * height, 0.94 * height),
        size: finalSize,
        rotate: randomBetween(-42, 42),
        dropX: randomBetween(-width * 0.22, width * 0.22),
        startRotate: randomBetween(-90, 90),
        zIndex: baseZIndex + Math.floor(randomBetween(0, 80)),
        delay: randomBetween(0, 0.2),
        duration: randomBetween(0.34, 0.52),
        falling: true,
      };
    });

    setItems([startItem, ...nextItems]);
  }, [onDrop]);

  const handlePointerMove = useCallback((event: PointerEvent) => {
    const currentDrag = drag.current;

    if (!currentDrag) {
      return;
    }

    setItems((current) =>
      current.map((item) =>
        item.id === currentDrag.id
          ? {
              ...item,
              x: event.clientX - currentDrag.offsetX,
              y: event.clientY - currentDrag.offsetY,
            }
          : item,
      ),
    );
  }, []);

  const stopDragging = useCallback(() => {
    const currentDrag = drag.current;
    drag.current = null;

    if (!currentDrag) {
      return;
    }

    setItems((current) =>
      current.map((item) =>
        item.id === currentDrag.id ? { ...item, dragging: false } : item,
      ),
    );
  }, []);

  useEffect(() => {
    window.addEventListener("pointermove", handlePointerMove);
    window.addEventListener("pointerup", stopDragging);
    window.addEventListener("pointercancel", stopDragging);

    return () => {
      window.removeEventListener("pointermove", handlePointerMove);
      window.removeEventListener("pointerup", stopDragging);
      window.removeEventListener("pointercancel", stopDragging);
    };
  }, [handlePointerMove, stopDragging]);

  return (
    <div
      className={styles.stage}
      onPointerDown={(event) => {
        if (event.target === event.currentTarget) {
          dropImages();
        }
      }}
      role="presentation"
    >
      {items.map((item) => {
        if (item.type === "start") {
          const startStyle = {
            "--x": `${item.x}px`,
            "--y": `${item.y}px`,
            "--rotate": `${item.rotate}deg`,
            "--drop-x": `${item.dropX}px`,
            "--start-rotate": `${item.startRotate}deg`,
            "--delay": `${item.delay}s`,
            "--duration": `${item.duration}s`,
            zIndex: item.zIndex,
            fontSize: `${item.size}px`,
          } as CSSProperties;

          return (
            <button
              className={`${styles.startType} ${
                item.falling ? styles.falling : ""
              }`}
              key={item.id}
              onAnimationEnd={() => {
                setItems((current) =>
                  current.map((currentItem) =>
                    currentItem.id === item.id
                      ? { ...currentItem, falling: false }
                      : currentItem,
                  ),
                );
              }}
              onClick={() => {
                if (!item.falling) {
                  onStart?.();
                }
              }}
              onPointerDown={(event) => {
                event.stopPropagation();
              }}
              style={startStyle}
              type="button"
              aria-label="START"
            >
              <span className={styles.startKey}>
                <svg className={styles.startArrow} viewBox="0 0 4 7" shapeRendering="crispEdges" aria-hidden="true">
                  <path d="M0 0h1v7H0zM1 1h1v5H1zM2 2h1v3H2zM3 3h1v1H3z" />
                </svg>
                START
              </span>
            </button>
          );
        }

        const aspectRatio = item.src?.includes("TAPE") ? 1.72 : 1;
        const imageStyle = {
          "--x": `${item.x}px`,
          "--y": `${item.y}px`,
          "--rotate": `${item.rotate}deg`,
          "--drop-x": `${item.dropX}px`,
          "--start-rotate": `${item.startRotate}deg`,
          "--delay": `${item.delay}s`,
          "--duration": `${item.duration}s`,
          zIndex: item.zIndex,
          width: `${item.size}px`,
          height: `${item.size / aspectRatio}px`,
        } as CSSProperties;

        return (
          <button
            className={`${styles.item} ${item.falling ? styles.falling : ""} ${
              item.dragging ? styles.dragging : ""
            }`}
            key={item.id}
            onAnimationEnd={() => {
              setItems((current) =>
                current.map((currentItem) =>
                  currentItem.id === item.id
                    ? { ...currentItem, falling: false }
                    : currentItem,
                ),
              );
            }}
            onPointerDown={(event) => {
              event.stopPropagation();
              event.currentTarget.setPointerCapture(event.pointerId);
              drag.current = {
                id: item.id,
                offsetX: event.clientX - item.x,
                offsetY: event.clientY - item.y,
              };
              setItems((current) =>
                current.map((currentItem) =>
                  currentItem.id === item.id
                    ? {
                        ...currentItem,
                        dragging: true,
                        zIndex: nextId.current++ + 220,
                      }
                    : currentItem,
                ),
              );
            }}
            style={imageStyle}
            type="button"
            aria-label="Move image"
          >
            <Image
              src={item.src ?? ""}
              alt=""
              fill
              sizes="320px"
              draggable={false}
              priority={false}
            />
          </button>
        );
      })}
    </div>
  );
}
