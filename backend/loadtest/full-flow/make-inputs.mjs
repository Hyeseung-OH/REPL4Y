// 전체 흐름 측정 입력 10개를 프론트의 buildFortuneRequest(frontend/src/lib/astro.ts)로 만든다. 외부 호출 없음.
// backend 폴더에서 실행: node loadtest/full-flow/make-inputs.mjs [출력 폴더]
import { existsSync, mkdirSync, readFileSync, rmSync, writeFileSync } from "node:fs";
import { createRequire } from "node:module";
import { join, resolve } from "node:path";
import { pathToFileURL } from "node:url";

// 합성 입력: [생년월일, 시, 분, 성별, 위도, 경도]
const PEOPLE = [
  ["1975-03-14", 4, 20, "M", 37.5665, 126.978],
  ["1979-11-02", 22, 45, "F", 35.1796, 129.0756],
  ["1983-07-28", 13, 5, "M", 35.8714, 128.6014],
  ["1986-01-09", 8, 50, "F", 37.4563, 126.7052],
  ["1990-05-21", 17, 30, "M", 35.1595, 126.8526],
  ["1993-09-17", 1, 15, "F", 36.3504, 127.3845],
  ["1996-12-30", 11, 40, "M", 35.5384, 129.3114],
  ["1999-04-06", 19, 10, "F", 33.4996, 126.5312],
  ["2003-08-12", 6, 35, "M", 37.8813, 127.7298],
  ["2007-02-24", 15, 55, "F", 35.8242, 127.148],
];

const frontend = resolve("../frontend");
const output = resolve(process.argv[2] ?? "docs/raw/full-flow/inputs");
if (existsSync(output)) throw new Error(`이미 있음: ${output}`);

// astro.ts를 JS로 바꾸고, 임시 위치에서도 찾을 수 있게 라이브러리 경로를 절대 경로로 바꾼다.
const ts = createRequire(join(frontend, "package.json"))("typescript");
const source = readFileSync(join(frontend, "src/lib/astro.ts"), "utf8");
const compiled = ts
  .transpileModule(source, { compilerOptions: { module: ts.ModuleKind.ESNext, target: ts.ScriptTarget.ES2022 } })
  .outputText.replace(/(["'])@orrery\/core\/(\w+)\1/g, (_, quote, name) =>
    JSON.stringify(pathToFileURL(join(frontend, "node_modules/@orrery/core/dist", `${name}.js`)).href));

mkdirSync(output, { recursive: true });
const generated = join(output, "astro.generated.mjs");
writeFileSync(generated, compiled);
const { buildFortuneRequest } = await import(pathToFileURL(generated).href);
rmSync(generated);

for (const [index, [birthDate, birthHour, birthMinute, gender, lat, lon]] of PEOPLE.entries()) {
  const request = await buildFortuneRequest({ birthDate, birthHour, birthMinute, gender, city: { lat, lon } });
  const name = `${String(index + 1).padStart(2, "0")}.json`;
  writeFileSync(join(output, name), JSON.stringify(request, null, 1));
  const { saju, ziwei, natal } = request.astroData;
  console.log(name, birthDate, gender, `saju=${saju.length} ziwei=${ziwei.length} natal=${natal.length}`);
}
