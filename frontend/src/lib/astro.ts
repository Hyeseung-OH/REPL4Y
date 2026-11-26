import { calculateNatal } from "@orrery/core/natal";
import { calculateSaju } from "@orrery/core/saju";
import type { BirthInput } from "@orrery/core/types";
import { createChart, getDaxianList } from "@orrery/core/ziwei";
import type { City } from "@orrery/core/cities";

export type Gender = "M" | "F";

export type FortuneFormValues = {
  birthDate: string;
  birthHour: number | null;
  birthMinute: number | null;
  gender: Gender;
  city: City;
};

export type FortuneRequestPayload = {
  user: {
    birthDate: string;
    birthHour: number;
    birthMinute: number;
    gender: Gender;
    birthPlace: {
      latitude: number;
      longitude: number;
    };
  };
  astroData: {
    saju: string;
    ziwei: string;
    natal: string;
  };
};

const PILLAR_LABELS = ["시주", "일주", "월주", "년주"];

function truncate(value: string, maxLength = 1900) {
  return value.length > maxLength ? `${value.slice(0, maxLength - 1)}…` : value;
}

function parseBirthDate(birthDate: string) {
  const [year, month, day] = birthDate.split("-").map(Number);
  return { year, month, day };
}

function toBirthInput(values: FortuneFormValues): BirthInput {
  const { year, month, day } = parseBirthDate(values.birthDate);
  const unknownTime = values.birthHour === null || values.birthMinute === null;
  const hour = values.birthHour ?? 12;
  const minute = values.birthMinute ?? 0;

  return {
    year,
    month,
    day,
    hour,
    minute,
    gender: values.gender,
    unknownTime,
    latitude: values.city.lat,
    longitude: values.city.lon,
  };
}

function formatSaju(input: BirthInput) {
  const result = calculateSaju(input);
  const pillars = result.pillars
    .map((detail, index) => {
      const label = PILLAR_LABELS[index] ?? `${index + 1}주`;
      return `${label}: ${detail.pillar.ganzi} / 천간십신 ${detail.stemSipsin} / 지지십신 ${detail.branchSipsin} / 12운성 ${detail.unseong} / 신살 ${detail.sinsal}`;
    })
    .join("; ");
  const daewoon = result.daewoon
    .slice(0, 6)
    .map((item) => `${item.age}세 ${item.ganzi}`)
    .join(", ");
  const gongmang = `공망: ${result.gongmang.branches.join(", ")}`;
  const relationPairs = Array.from(result.relations.pairs.entries())
    .slice(0, 6)
    .map(([key, pair]) => {
      const stems = pair.stem.map((item) => item.type).join("/");
      const branches = pair.branch.map((item) => item.type).join("/");
      return `${key}: 천간 ${stems || "없음"}, 지지 ${branches || "없음"}`;
    })
    .join("; ");

  return truncate(
    [
      input.unknownTime ? "출생시간 미상(정오 기준 보정)." : null,
      pillars,
      `대운: ${daewoon}`,
      gongmang,
      relationPairs ? `합충형파해: ${relationPairs}` : null,
    ]
      .filter(Boolean)
      .join(" "),
  );
}

function formatZiwei(input: BirthInput) {
  const chart = createChart(
    input.year,
    input.month,
    input.day,
    input.hour,
    input.minute,
    input.gender === "M",
  );
  const palaces = Object.values(chart.palaces)
    .slice(0, 12)
    .map((palace) => {
      const stars = palace.stars
        .slice(0, 4)
        .map((star) => `${star.name}${star.brightness}${star.siHua ? `(${star.siHua})` : ""}`)
        .join(", ");
      return `${palace.name}(${palace.ganZhi}${palace.isShenGong ? ", 신궁" : ""}): ${stars || "주요성 없음"}`;
    })
    .join("; ");
  const daxian = getDaxianList(chart)
    .slice(0, 6)
    .map((item) => `${item.ageStart}-${item.ageEnd}세 ${item.palaceName} ${item.ganZhi}`)
    .join(", ");

  return truncate(
    [
      input.unknownTime ? "출생시간 미상(정오 기준 명반)." : null,
      `명궁 ${chart.mingGongZhi}, 신궁 ${chart.shenGongZhi}, 오행국 ${chart.wuXingJu.name}.`,
      `궁별 주요성: ${palaces}`,
      `대한: ${daxian}`,
    ]
      .filter(Boolean)
      .join(" "),
  );
}

async function formatNatal(input: BirthInput) {
  const chart = await calculateNatal(input);
  const planets = chart.planets
    .map((planet) => {
      const retrograde = planet.isRetrograde ? " R" : "";
      const house = planet.house ? ` ${planet.house}H` : "";
      return `${planet.id} ${planet.sign} ${planet.degreeInSign.toFixed(1)}°${house}${retrograde}`;
    })
    .join(", ");
  const angles = chart.angles
    ? `ASC ${chart.angles.asc.sign} ${chart.angles.asc.degreeInSign.toFixed(1)}°, MC ${chart.angles.mc.sign} ${chart.angles.mc.degreeInSign.toFixed(1)}°`
    : "출생시간 미상으로 ASC/하우스 제외";
  const houses = chart.houses
    .slice(0, 12)
    .map((house) => `${house.number}H ${house.sign} ${house.degreeInSign.toFixed(1)}°`)
    .join(", ");
  const aspects = chart.aspects
    .slice(0, 12)
    .map((aspect) => `${aspect.planet1}-${aspect.planet2} ${aspect.type} orb ${aspect.orb.toFixed(1)}°`)
    .join(", ");

  return truncate(
    [`행성: ${planets}`, `앵글: ${angles}`, houses ? `하우스: ${houses}` : null, `주요 각: ${aspects}`]
      .filter(Boolean)
      .join(" "),
  );
}

export async function buildFortuneRequest(values: FortuneFormValues): Promise<FortuneRequestPayload> {
  const input = toBirthInput(values);

  return {
    user: {
      birthDate: values.birthDate,
      birthHour: values.birthHour ?? 12,
      birthMinute: values.birthMinute ?? 0,
      gender: values.gender,
      birthPlace: {
        latitude: values.city.lat,
        longitude: values.city.lon,
      },
    },
    astroData: {
      saju: formatSaju(input),
      ziwei: formatZiwei(input),
      natal: await formatNatal(input),
    },
  };
}
