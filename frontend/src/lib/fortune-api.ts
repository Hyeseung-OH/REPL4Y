import type { FortuneRequestPayload } from "./astro";
import { normalizeFortunePayload, type FortuneResultPayload } from "./fortune-result";

export type FortuneApiResponse<T = unknown> = {
  code: string;
  message: string;
  data: T;
};

function getApiBaseUrl() {
  const baseUrl = process.env.NEXT_PUBLIC_API_BASE_URL ?? "http://localhost:8080";
  return baseUrl.replace(/\/$/, "");
}

function waitForFortuneResult(hash: string) {
  return new Promise<FortuneResultPayload>((resolve, reject) => {
    const eventSource = new EventSource(`${getApiBaseUrl()}/api/v1/fortune/stream/${encodeURIComponent(hash)}`);
    const timeoutId = window.setTimeout(() => {
      eventSource.close();
      reject(new Error("Fortune analysis timed out."));
    }, 135_000);

    const finish = (callback: () => void) => {
      window.clearTimeout(timeoutId);
      eventSource.close();
      callback();
    };

    eventSource.addEventListener("result", (event) => {
      try {
        const result = normalizeFortunePayload(JSON.parse(event.data));

        if (!result) {
          throw new Error("The fortune result response is invalid.");
        }

        finish(() => resolve(result));
      } catch (error) {
        finish(() => reject(error));
      }
    });

    eventSource.addEventListener("error", (event) => {
      if (event instanceof MessageEvent) {
        finish(() => reject(new Error(event.data || "Fortune analysis failed.")));
      } else if (eventSource.readyState === EventSource.CLOSED) {
        finish(() => reject(new Error("The fortune result stream was closed.")));
      }
    });
  });
}

export async function postFortuneAnalysis(payload: FortuneRequestPayload) {
  const response = await fetch(`${getApiBaseUrl()}/api/v1/fortune/analyze`, {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
    },
    body: JSON.stringify(payload),
  });

  const body = (await response.json().catch(() => null)) as FortuneApiResponse<FortuneResultPayload> | null;

  if (!response.ok) {
    throw new Error(body?.message ?? `Fortune request failed: ${response.status}`);
  }

  if (!body?.data) {
    throw new Error("The fortune response is empty.");
  }

  if (body.data.cacheSource !== "PENDING") {
    if (!body.data.result) {
      throw new Error("The fortune result response is invalid.");
    }

    return body;
  }

  if (!body.data.hash) {
    throw new Error("The pending fortune response does not include a hash.");
  }

  const result = await waitForFortuneResult(body.data.hash);

  return { ...body, data: result };
}
