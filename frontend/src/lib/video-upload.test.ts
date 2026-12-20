import { describe, expect, it, vi } from "vitest";
import { clockOf, formatDuration, isCaptionFile, videoProblem, waitUntilReady } from "./video-upload";

const config = { enabled: true, maxBytes: 100 * 1024 * 1024, maxSeconds: 180, types: ["video/mp4", "video/webm", "video/quicktime"] };

vi.mock("./api-client", () => ({
  apiGet: vi
    .fn()
    .mockResolvedValueOnce({ id: "v1", status: "processing" })
    .mockResolvedValueOnce({ id: "v1", status: "ready", src: "/api/videos/v1/stream" }),
  apiSend: vi.fn(),
  csrfHeaders: vi.fn(),
}));

describe("videoProblem", () => {
  it("accepts a short mp4 within the limits", () => {
    expect(videoProblem({ type: "video/mp4", size: 1000 }, config, 30)).toBeNull();
  });

  it("explains each limit in plain words", () => {
    expect(videoProblem({ type: "image/gif", size: 10 }, config, null)).toBe("Use um vídeo MP4, WebM ou MOV.");
    expect(videoProblem({ type: "video/mp4", size: 200 * 1024 * 1024 }, config, 10)).toBe("Use um vídeo de até 100 MB.");
    expect(videoProblem({ type: "video/mp4", size: 10 }, config, 400)).toBe("Use um vídeo de até 3 min.");
    expect(videoProblem({ type: "video/mp4", size: 10 }, { ...config, enabled: false }, 10)).toBe("O envio de vídeo ainda não está disponível.");
  });
});

describe("durations", () => {
  it("writes durations for people and for the player", () => {
    expect(formatDuration(45_000)).toBe("45 s");
    expect(formatDuration(120_000)).toBe("2 min");
    expect(formatDuration(95_400)).toBe("1 min 35 s");
    expect(clockOf(65_000)).toBe("1:05");
  });

  it("recognizes caption files", () => {
    expect(isCaptionFile("legenda.SRT")).toBe(true);
    expect(isCaptionFile("legenda.vtt")).toBe(true);
    expect(isCaptionFile("legenda.txt")).toBe(false);
  });
});

describe("waitUntilReady", () => {
  it("asks again until the conversion ends", async () => {
    const wait = vi.fn().mockResolvedValue(undefined);
    const video = await waitUntilReady("v1", wait);
    expect(video.status).toBe("ready");
    expect(wait).toHaveBeenCalledTimes(1);
  });
});
