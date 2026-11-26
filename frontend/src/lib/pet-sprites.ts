// Pixel sprites for the result screen. 32x30 grid.
// Tones: I ink, S shade, L light, A accent. Each sprite is returned as SVG path data per tone.

export type Tone = "I" | "S" | "L" | "A";
export type SpritePaths = Record<Tone, string>;
type Cell = Tone | "";
type Grid = Cell[][];
type Point = [number, number];
type Painter = (s: Grid, f: number) => void;

export type PetKey =
  | "dreamy"
  | "calm"
  | "warm"
  | "energetic"
  | "bright"
  | "sad"
  | "romantic"
  | "introspective"
  | "atmospheric";
export type SpriteKey = PetKey | "egg" | "crack" | "burst";
export type StickerName = "heart" | "star" | "flower" | "bow";

const W = 32, H = 30;
const blank = function (): Grid { return Array.from({ length: H }, function () { return Array<Cell>(W).fill(''); }); };
const set = function (g: Grid, x: number, y: number, c: Tone) { if (x >= 0 && x < W && y >= 0 && y < H) g[y][x] = c; };
const rect = function (g: Grid, x: number, y: number, w: number, h: number, c: Tone) { for (let j = y; j < y + h; j++) for (let i = x; i < x + w; i++) set(g, i, j, c); };
const rrect = function (g: Grid, x: number, y: number, w: number, h: number, c: Tone) {
  rect(g, x + 1, y, w - 2, h, c);
  rect(g, x, y + 1, w, h - 2, c);
};
const inside = function (x: number, y: number, cx: number, cy: number, rx: number, ry: number) {
  const dx = (x + 0.5 - cx) / rx, dy = (y + 0.5 - cy) / ry;
  return dx * dx + dy * dy <= 1;
};
const ell = function (g: Grid, cx: number, cy: number, rx: number, ry: number, c: Tone, keep?: (x: number, y: number) => boolean) {
  for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) if (inside(x, y, cx, cy, rx, ry) && (!keep || keep(x, y))) g[y][x] = c;
};
const art = function (g: Grid, x: number, y: number, rows: string[]) {
  rows.forEach(function (row, j) { row.split('').forEach(function (c, i) { if (c !== '.') set(g, x + i, y + j, c as Tone); }); });
};
// Draw a shape on its own layer, shade its lower-right edge, outline it, then merge.
const layer = function (base: Grid, draw: (g: Grid) => void, shade?: boolean) {
  const g = blank();
  draw(g);
  const filled = function (x: number, y: number) { return y >= 0 && y < H && x >= 0 && x < W && g[y][x] !== ''; };
  const shaded: Point[] = [], edge: Point[] = [];
  for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) {
    if (shade && g[y][x] === 'L' && !filled(x + 1, y + 2)) shaded.push([x, y]);
    if (!filled(x, y) && (filled(x - 1, y) || filled(x + 1, y) || filled(x, y - 1) || filled(x, y + 1))) edge.push([x, y]);
  }
  shaded.forEach(function (p) { g[p[1]][p[0]] = 'S'; });
  edge.forEach(function (p) { g[p[1]][p[0]] = 'I'; });
  for (let j = 0; j < H; j++) for (let i = 0; i < W; i++) if (g[j][i]) base[j][i] = g[j][i];
};

const draw: Record<SpriteKey, Painter> = {} as Record<SpriteKey, Painter>;
Object.assign(draw, {
  // dreamy: a jellyfish drifting with headphones on
  dreamy: function (s: Grid, f: number) {
    const wave = [0, 0, 1, 1, 0, 0, -1, -1];
    layer(s, function (g) {
      [10, 15, 20].forEach(function (x0, i) {
        for (let y = 17; y < (i === 1 ? 28 : 26); y++) rect(g, x0 + wave[(y + f * 4) % 8], y, 2, 1, 'S');
      });
    });
    layer(s, function (g) {
      ell(g, 16, 12, 9.5, 9.5, 'L', function (x, y) { return y < 16; });
      [9.4, 13.8, 18.2, 22.6].forEach(function (cx) { ell(g, cx, 16, 2.6, 2.2, 'L'); });
    }, true);
    rect(s, 19, 6, 2, 2, 'S'); set(s, 22, 9, 'S'); set(s, 12, 5, 'S');
    layer(s, function (g) {
      ell(g, 16, 12, 11.4, 11, 'A', function (x, y) { return y < 10 && !inside(x, y, 16, 12, 9.6, 9.2); });
      rrect(g, 4, 9, 4, 8, 'A'); rrect(g, 24, 9, 4, 8, 'A');
    });
    art(s, 10, 11, ['.II.', 'I..I']); art(s, 18, 11, ['.II.', 'I..I']);
    rect(s, 15, 14, 2, 2, 'I'); rect(s, 9, 14, 2, 1, 'A'); rect(s, 21, 14, 2, 1, 'A');
    const up = f ? 1 : 0;
    art(s, 26, 21 - up, ['..II..', '.ILLI.', 'ILALLI', 'ILLLLI', '.ILLI.', '..II..']);
    art(s, 28, 15 - up * 2, ['.II.', 'ILLI', 'ILLI', '.II.']);
    art(s, 1, f ? 2 : 22, ['.I.', 'III', '.I.']);
  },
  // calm: a loaf cat, headphones resting on its neck
  calm: function (s: Grid, f: number) {
    layer(s, function (g) {
      const tail = f ? [[26, 26], [28, 26], [29.5, 25], [30, 23]] : [[26, 24], [28, 23], [29, 21], [29, 19], [28, 17.5]];
      tail.forEach(function (p) { ell(g, p[0], p[1], 1.5, 1.5, 'S'); });
    });
    layer(s, function (g) {
      ell(g, 16, 22, 11.5, 6.4, 'L'); ell(g, 16, 14, 9.6, 7.8, 'L');
      for (let k = 0; k < 7; k++) { rect(g, 7, 3 + k, k + 2, 1, 'L'); rect(g, 23 - k, 3 + k, k + 2, 1, 'L'); }
    }, true);
    art(s, 8, 5, ['S..', 'SS.', 'SSS']); art(s, 21, 5, ['..S', '.SS', 'SSS']);
    rect(s, 12, 7, 1, 2, 'S'); rect(s, 15, 7, 2, 3, 'S'); rect(s, 19, 7, 1, 2, 'S');
    layer(s, function (g) {
      ell(g, 16, 18.5, 9, 4.8, 'A', function (x, y) { return y >= 20 && !inside(x, y, 16, 18.5, 7, 3); });
      rrect(g, 5, 18, 4, 6, 'A'); rrect(g, 23, 18, 4, 6, 'A');
    });
    art(s, 10, 13, f ? ['....', 'IIII'] : ['IIII', '.II.']); art(s, 18, 13, f ? ['....', 'IIII'] : ['IIII', '.II.']);
    rect(s, 15, 15, 2, 1, 'A'); art(s, 13, 16, ['I.II.I', '.I..I.']);
    rect(s, 5, 15, 4, 1, 'I'); rect(s, 23, 15, 4, 1, 'I');
    rect(s, 13, 26, 1, 2, 'I'); rect(s, 18, 26, 1, 2, 'I');
    art(s, 0, f ? 2 : 4, ['..III', '..I.I', '..I..', 'III..', 'III..']);
  },
  // warm: a walking cassette tape whose reels are its eyes
  warm: function (s: Grid, f: number) {
    layer(s, function (g) {
      rect(g, 9, f ? 24 : 25, 4, 3, 'S'); rect(g, 19, f ? 25 : 24, 4, 3, 'S');
    });
    layer(s, function (g) { rrect(g, 4, 7, 24, 17, 'L'); }, true);
    rect(s, 7, 9, 18, 11, 'A'); rect(s, 7, 9, 18, 2, 'S');
    ell(s, 11.5, 14.5, 2.7, 2.7, 'I'); ell(s, 20.5, 14.5, 2.7, 2.7, 'I');
    set(s, f ? 12 : 10, f ? 15 : 13, 'L'); set(s, f ? 21 : 19, f ? 15 : 13, 'L');
    art(s, 14, 17, ['I..I', '.II.']);
    rect(s, 10, 21, 12, 2, 'S'); rect(s, 12, 21, 2, 2, 'I'); rect(s, 18, 21, 2, 2, 'I');
    set(s, 5, 8, 'I'); set(s, 26, 8, 'I');
    layer(s, function (g) {
      ell(g, 16, 13, 13.6, 11, 'A', function (x, y) { return y < 7 && !inside(x, y, 16, 13, 11.6, 9); });
      rrect(g, 2, 10, 4, 8, 'A'); rrect(g, 26, 10, 4, 8, 'A');
    });
    art(s, 27, f ? 1 : 0, ['.I.I.', 'IIIII', 'IIIII', '.III.', '..I..']);
  }
});

const heartRows = ['.AA..AA.', 'ALAAAAAA', 'AAAAAAAA', 'AAAAAAAA', '.AAAAAA.', '..AAAA..', '...AA...'];
const spark = function (s: Grid, x: number, y: number) { art(s, x, y, ['.I.', 'III', '.I.']); };

// energetic: a rabbit jumping with both arms up
draw.energetic = function (s: Grid, f: number) {
  layer(s, function (g) {
    ell(g, 5.5, f ? 18 : 22, 2.4, 2.4, 'L'); ell(g, 26.5, f ? 18 : 22, 2.4, 2.4, 'L');
    ell(g, 12, 28, 3.2, 1.6, 'L'); ell(g, 20, 28, 3.2, 1.6, 'L');
  });
  layer(s, function (g) {
    ell(g, 11.5, 6.5, 2.8, 6.4, 'L'); ell(g, 20.5, 6.5, 2.8, 6.4, 'L');
    ell(g, 16, 24, 6.2, 4.4, 'L'); ell(g, 16, 16.5, 9, 7, 'L');
  }, true);
  rect(s, 11, 3, 1, 6, 'A'); rect(s, 20, 3, 1, 6, 'A');
  layer(s, function (g) { rrect(g, 5, 12, 4, 7, 'A'); rrect(g, 23, 12, 4, 7, 'A'); });
  rect(s, 11, 14, 2, 3, 'I'); rect(s, 19, 14, 2, 3, 'I'); set(s, 11, 14, 'L'); set(s, 19, 14, 'L');
  art(s, 14, 18, ['IIII', 'IAAI', '.II.']);
  rect(s, 9, 18, 2, 1, 'A'); rect(s, 21, 18, 2, 1, 'A');
  layer(s, function (g) { art(g, f ? 28 : 1, 2, ['..A', '.AA', 'AAA', '.A.', 'A..']); });
};

// bright and happy: a sun in sunglasses with turning rays
draw.bright = function (s: Grid, f: number) {
  layer(s, function (g) {
    for (let k = 0; k < 8; k++) {
      const a = (k + (f ? 0.5 : 0)) * Math.PI / 4;
      ell(g, 16 + Math.cos(a) * 12.4, 15 + Math.sin(a) * 12.4, 1.9, 1.9, 'A');
    }
  });
  layer(s, function (g) { ell(g, 16, 15, 9.4, 9.4, 'L'); }, true);
  rrect(s, 8, 11, 7, 5, 'I'); rrect(s, 17, 11, 7, 5, 'I'); rect(s, 15, 12, 2, 1, 'I');
  art(s, 9, 12, ['LL', 'L.']); art(s, 18, 12, ['LL', 'L.']);
  art(s, 12, 18, ['IIIIIIII', '.ILLLLI.', '..IAAI..', '...II...']);
  rect(s, 8, 17, 2, 1, 'A'); rect(s, 22, 17, 2, 1, 'A');
};

// melancholy and sad: a rain cloud with headphones
draw.sad = function (s: Grid, f: number) {
  layer(s, function (g) {
    [8, 15, 22].forEach(function (x, i) { art(g, x, 22 + ((i + f) % 2) * 2, ['.A.', '.A.', 'AAA', 'AAA', '.A.']); });
  });
  layer(s, function (g) { ell(g, 16, 13, 12.4, 11, 'A', function (x, y) { return y < 10 && !inside(x, y, 16, 13, 10.6, 9.2); }); });
  layer(s, function (g) {
    ell(g, 9.5, 14, 5.6, 5.6, 'L'); ell(g, 16, 10.5, 7.4, 7, 'L'); ell(g, 22.5, 14, 5.6, 5.6, 'L'); rect(g, 8, 14, 16, 6, 'L');
  }, true);
  layer(s, function (g) { rrect(g, 2, 10, 4, 8, 'A'); rrect(g, 26, 10, 4, 8, 'A'); });
  art(s, 10, 12, ['..II', 'II..']); art(s, 18, 12, ['II..', '..II']);
  art(s, 14, 16, ['.II.', 'I..I']);
  rect(s, 11, 14 + f, 2, 2, 'A');
};

// romantic: a bear hugging a beating heart
draw.romantic = function (s: Grid, f: number) {
  layer(s, function (g) {
    ell(g, 8.5, 6.5, 3.6, 3.6, 'L'); ell(g, 23.5, 6.5, 3.6, 3.6, 'L');
    ell(g, 16, 23, 8.6, 6.4, 'L'); ell(g, 16, 13, 10, 8.4, 'L');
  }, true);
  rect(s, 7, 5, 2, 2, 'A'); rect(s, 23, 5, 2, 2, 'A');
  ell(s, 16, 16, 4.2, 2.8, 'S'); rect(s, 15, 14, 2, 2, 'I'); art(s, 14, 16, ['.II.', 'I..I']);
  art(s, 10, 11, f ? ['II', '..'] : ['II', 'II']); art(s, 20, 11, ['II', 'II']);
  rect(s, 7, 15, 2, 1, 'A'); rect(s, 23, 15, 2, 1, 'A');
  layer(s, function (g) {
    if (f) ell(g, 16, 23, 1, 1, 'A');
    art(g, 12, 20 - f, heartRows);
  });
  layer(s, function (g) { ell(g, 8.8, 25, 2.4, 2.2, 'L'); ell(g, 23.2, 25, 2.4, 2.2, 'L'); });
  art(s, f ? 27 : 1, f ? 14 : 1, ['.A.A.', 'AAAAA', '.AAA.', '..A..']);
};

// introspective: an owl lost in thought
draw.introspective = function (s: Grid, f: number) {
  layer(s, function (g) { rect(g, 3, 27, 26, 2, 'A'); });
  layer(s, function (g) {
    ell(g, 16, 16.5, 10.4, 10.6, 'L');
    for (let k = 0; k < 5; k++) { rect(g, 6, 3 + k, k + 2, 1, 'L'); rect(g, 24 - k, 3 + k, k + 2, 1, 'L'); }
  }, true);
  ell(s, 6.8, 19, 2.2, 5.4, 'S'); ell(s, 25.2, 19, 2.2, 5.4, 'S');
  layer(s, function (g) { ell(g, 11.5, 13, 4.4, 4.4, 'A'); ell(g, 20.5, 13, 4.4, 4.4, 'A'); });
  ell(s, 11.5, 13, 2.9, 2.9, 'L'); ell(s, 20.5, 13, 2.9, 2.9, 'L');
  if (f) { rect(s, 10, 13, 4, 1, 'I'); rect(s, 18, 13, 4, 1, 'I'); }
  else { rect(s, 11, 12, 2, 3, 'I'); rect(s, 19, 12, 2, 3, 'I'); set(s, 11, 12, 'L'); set(s, 19, 12, 'L'); }
  art(s, 14, 16, ['IIII', 'IAAI', '.II.']);
  [[12, 21], [18, 21], [15, 23], [12, 25], [18, 25]].forEach(function (p) { art(s, p[0], p[1], ['S.S', '.S.']); });
  rect(s, 12, 27, 2, 1, 'I'); rect(s, 18, 27, 2, 1, 'I');
  rect(s, 27, 6, 1, 1, 'I'); rect(s, 28, 3, 2, 2, 'I'); if (!f) rect(s, 29, 0, 2, 2, 'I');
};

// atmospheric: a ringed planet floating among stars
draw.atmospheric = function (s: Grid, f: number) {
  const tilt = -0.28, cy = 16 - f;
  const ring = function (front: boolean) {
    layer(s, function (g) {
      for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) {
        const dx = x + 0.5 - 16, dy = y + 0.5 - cy - 2;
        const u = dx * Math.cos(tilt) + dy * Math.sin(tilt), v = -dx * Math.sin(tilt) + dy * Math.cos(tilt);
        const d = (u * u) / 240 + (v * v) / 24;
        if (d <= 1 && d >= 0.66 && (v > 0) === front) g[y][x] = 'A';
      }
    });
  };
  ring(false);
  layer(s, function (g) { ell(g, 16, cy, 8.2, 8.2, 'L'); }, true);
  rect(s, 18, cy - 7, 2, 2, 'S'); set(s, 11, cy - 5, 'S');
  ring(true);
  art(s, 11, cy - 4, ['.II.', 'I..I']); art(s, 18, cy - 4, ['.II.', 'I..I']);
  art(s, 14, cy - 1, ['I..I', '.II.']);
  spark(s, 1, f ? 3 : 5); spark(s, 27, f ? 25 : 23); set(s, f ? 27 : 29, 4, 'I'); set(s, 3, f ? 26 : 24, 'I');
};

// Die-cut pixel stickers for the player body.
const stickers = {
  heart: heartRows,
  star: ['....AA....', '....AA....', '...AAAA...', 'AAAALAAAAA', '.AALAAAAA.', '..AAAAAA..', '..AAAAAA..', '.AAA..AAA.', '.AA....AA.'],
  flower: ['....AAA....', '...AAAAA...', '.AA.AAA.AA.', 'AAAAALAAAAA', 'AAAALLLAAAA', '.AAAALAAAA.', '...AAAAA...', '..AAA.AAA..', '..AA...AA..'],
  bow: ['AA.......AA', 'AAAA...AAAA', 'ALAAAAAAAAA', 'AAAAALAAAAA', 'AAAA...AAAA', 'AA.......AA'],
  spark: ['...A...', '...A...', '..AAA..', 'AAALAAA', '..AAA..', '...A...', '...A...']
};

const paths = function (s: Grid): SpritePaths {
  const out = { I: '', S: '', L: '', A: '' };
  for (let y = 0; y < s.length; y++) {
    for (let x = 0; x < s[y].length;) {
      const c = s[y][x];
      let n = 1;
      while (x + n < s[y].length && s[y][x + n] === c) n++;
      if (c) out[c] += 'M' + x + ' ' + y + 'h' + n + 'v1h-' + n + 'z';
      x += n;
    }
  }
  return out;
};

const egg = function (s: Grid) {
  layer(s, function (g) { ell(g, 16, 19.5, 9, 8.5, 'L'); ell(g, 16, 16, 7.4, 10, 'L'); }, true);
  const zig = [0, 1, 2, 1];
  for (let x = 0; x < W; x++) for (let k = 0; k < 2; k++) {
    const y = 18 + zig[x % 4] + k;
    if (s[y][x] === 'L' || s[y][x] === 'S') s[y][x] = 'A';
  }
};
draw.egg = egg;
draw.crack = function (s) {
  egg(s);
  [[8, 14], [9, 13], [10, 12], [11, 13], [12, 14], [13, 13], [14, 12], [15, 13], [16, 14], [17, 13], [18, 12], [19, 13], [20, 14], [21, 13], [22, 12], [23, 13]].forEach(function (p) { set(s, p[0], p[1], 'I'); });
};
draw.burst = function (s) {
  const whole = blank();
  egg(whole);
  const cut = function (x: number) { return 15 + [0, 1, 2, 1][x % 4]; };
  for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) {
    const cell = whole[y][x];
    if (!cell) continue;
    if (y > cut(x)) set(s, x, y, cell);
    else if (y < cut(x)) set(s, x, y - 6, cell);
  }
  for (let i = 8; i < 24; i++) { set(s, i, cut(i), 'I'); set(s, i, cut(i) - 6, 'I'); }
  [[2, 8], [28, 6], [3, 20], [27, 19]].forEach(function (p) { art(s, p[0], p[1], ['.I.', 'III', '.I.']); });
};

export const PET_NAMES: Record<PetKey, string> = {
  dreamy: "몽환 해파리",
  calm: "식빵 고양이",
  warm: "카세트 친구",
  energetic: "점프 토끼",
  bright: "선글라스 햇님",
  sad: "비구름",
  romantic: "하트 곰",
  introspective: "생각 부엉이",
  atmospheric: "고리 행성",
};

// The API returns free-form mood text, so match on word stems. Earlier rows win
// ("bittersweet" must be read as sad before "sweet" is read as romantic).
const MOOD_KEYWORDS: Array<[PetKey, RegExp]> = [
  ["sad", /sad|melanchol|bittersweet|lonely|sorrow|wistful|gloom|blue|슬픈|슬픔|멜랑|쓸쓸|외로|우울|애잔/],
  ["dreamy", /dream|ethereal|hazy|mystic|surreal|floating|몽환|꿈|신비/],
  ["energetic", /energ|upbeat|power|dynamic|passion|intense|excit|vibrant|groov|fier|에너지|활기|역동|신나|신난|열정|강렬/],
  ["romantic", /romantic|love|sensual|sweet|tender|로맨틱|낭만|사랑|설레|설렘|달콤|감미/],
  ["bright", /bright|happy|joy|cheer|uplift|hope|optimis|sunny|playful|밝|행복|즐거|희망|경쾌|상쾌|유쾌/],
  ["calm", /calm|peace|relax|chill|mellow|quiet|seren|soft|tranquil|차분|잔잔|평온|평화|고요|편안|여유/],
  ["warm", /warm|nostalg|cozy|comfort|retro|sentimental|따뜻|따스|포근|향수|추억|그리운|그리움|아련/],
  ["introspective", /introspect|reflect|thought|contemplat|deep|meditat|focus|내면|사색|성찰|깊|명상/],
  ["atmospheric", /atmospher|ambient|cosmic|space|cinematic|spacious|분위기|우주|광활/],
];

export function pickPet(moodEn?: string, moodKo?: string): PetKey {
  // The English mood is the more consistent field, so it is checked first.
  for (const mood of [moodEn, moodKo]) {
    const match = mood && MOOD_KEYWORDS.find(([, pattern]) => pattern.test(mood.toLowerCase()));

    if (match) {
      return match[0];
    }
  }

  // Unknown moods still get a stable character.
  const keys = Object.keys(PET_NAMES) as PetKey[];
  const sum = Array.from(`${moodEn ?? ""}${moodKo ?? ""}`).reduce((total, char) => total + char.charCodeAt(0), 0);

  return keys[sum % keys.length];
}

export function getSprite(key: SpriteKey, frame = 0): SpritePaths {
  const grid = blank();
  draw[key](grid, frame);
  return paths(grid);
}

// 15x15 grid: shape, ink outline, then a light die-cut border.
export function getSticker(name: StickerName): SpritePaths {
  const rows = stickers[name];
  const grid = blank();
  const left = Math.floor((15 - rows[0].length) / 2);
  const top = Math.floor((15 - rows.length) / 2);
  layer(grid, (g) => art(g, left, top, rows));
  const edge: Point[] = [];

  for (let y = 0; y < 15; y++) {
    for (let x = 0; x < 15; x++) {
      if (grid[y][x]) continue;
      if (grid[y]?.[x - 1] || grid[y]?.[x + 1] || grid[y - 1]?.[x] || grid[y + 1]?.[x]) edge.push([x, y]);
    }
  }

  edge.forEach(([x, y]) => {
    grid[y][x] = "L";
  });
  return paths(grid);
}
