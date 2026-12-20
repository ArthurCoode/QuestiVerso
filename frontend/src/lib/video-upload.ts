import { apiGet, apiSend, csrfHeaders } from "./api-client";
import { ApiError } from "./api-error";
import type { Video, VideoConfig } from "./types";

type Intent = { id: string; url: string; headers: Record<string, string>; direct: boolean; maxBytes: number; maxSeconds: number };

export type VideoProgress = { stage: "checking" | "sending" | "converting"; percent: number };

const POLL_MS = 1500;
const POLL_LIMIT_MS = 10 * 60 * 1000;

export function videoProblem(file: { type: string; size: number }, config: VideoConfig, seconds: number | null): string | null {
  if (!config.enabled) {
    return "O envio de vídeo ainda não está disponível.";
  }
  if (!config.types.includes(file.type)) {
    return "Use um vídeo MP4, WebM ou MOV.";
  }
  if (file.size > config.maxBytes) {
    return `Use um vídeo de até ${Math.round(config.maxBytes / (1024 * 1024))} MB.`;
  }
  if (seconds !== null && seconds > config.maxSeconds + 1) {
    return `Use um vídeo de até ${formatDuration(config.maxSeconds * 1000)}.`;
  }
  return null;
}

export function formatDuration(ms: number): string {
  const total = Math.max(0, Math.round(ms / 1000));
  const minutes = Math.floor(total / 60);
  const seconds = total % 60;
  if (minutes === 0) {
    return `${seconds} s`;
  }
  return seconds === 0 ? `${minutes} min` : `${minutes} min ${seconds} s`;
}

export function clockOf(ms: number): string {
  const total = Math.max(0, Math.round(ms / 1000));
  return `${Math.floor(total / 60)}:${String(total % 60).padStart(2, "0")}`;
}

export function isCaptionFile(name: string): boolean {
  return /\.(vtt|srt)$/i.test(name);
}

function durationOf(file: File): Promise<number | null> {
  return new Promise((resolve) => {
    const video = document.createElement("video");
    const url = URL.createObjectURL(file);
    const done = (value: number | null) => {
      URL.revokeObjectURL(url);
      resolve(value);
    };
    video.preload = "metadata";
    video.onloadedmetadata = () => done(Number.isFinite(video.duration) ? video.duration : null);
    video.onerror = () => done(null);
    video.src = url;
  });
}

function send(intent: Intent, file: File, headers: Record<string, string>, onProgress: (percent: number) => void): Promise<void> {
  return new Promise((resolve, reject) => {
    const request = new XMLHttpRequest();
    request.open("PUT", intent.url);
    Object.entries({ ...intent.headers, ...headers }).forEach(([name, value]) => request.setRequestHeader(name, value));
    request.upload.onprogress = (event) => {
      if (event.lengthComputable) {
        onProgress(Math.round((event.loaded / event.total) * 100));
      }
    };
    request.onload = () =>
      request.status >= 200 && request.status < 300 ? resolve() : reject(new ApiError(request.status, "O envio do vídeo falhou. Tente de novo."));
    request.onerror = () => reject(new ApiError(0, "A conexão caiu durante o envio. Tente de novo."));
    request.send(file);
  });
}

export async function waitUntilReady(id: string, wait = (ms: number) => new Promise((resolve) => setTimeout(resolve, ms))): Promise<Video> {
  const started = Date.now();
  while (Date.now() - started < POLL_LIMIT_MS) {
    const video = await apiGet<Video>(`/api/videos/${id}`);
    if (video.status === "ready") {
      return video;
    }
    if (video.status === "failed") {
      throw new ApiError(400, video.error ?? "Não conseguimos converter este vídeo.");
    }
    await wait(POLL_MS);
  }
  throw new ApiError(408, "A conversão está demorando. Tente de novo em alguns minutos.");
}

export async function uploadVideo(file: File, onProgress: (progress: VideoProgress) => void): Promise<Video> {
  onProgress({ stage: "checking", percent: 0 });
  const config = await apiGet<VideoConfig>("/api/videos/config");
  const problem = videoProblem(file, config, await durationOf(file));
  if (problem) {
    throw new ApiError(400, problem);
  }
  let intent: Intent;
  try {
    intent = await apiSend<Intent>("POST", "/api/videos", { contentType: file.type, size: file.size });
  } catch (error) {
    if (error instanceof ApiError && error.fields.file) {
      throw new ApiError(error.status, error.fields.file);
    }
    throw error;
  }
  await send(intent, file, intent.direct ? {} : await csrfHeaders(), (percent) => onProgress({ stage: "sending", percent }));
  onProgress({ stage: "converting", percent: 100 });
  await apiSend<Video>("POST", `/api/videos/${intent.id}/complete`);
  return waitUntilReady(intent.id);
}

export async function sendCaptions(videoId: string, file: File): Promise<Video> {
  if (!isCaptionFile(file.name)) {
    throw new ApiError(400, "Use uma legenda .vtt ou .srt.");
  }
  if (file.size > 100_000) {
    throw new ApiError(413, "Use uma legenda de até 100 KB.");
  }
  try {
    return await apiSend<Video>("PUT", `/api/videos/${videoId}/captions`, { text: await file.text() });
  } catch (error) {
    if (error instanceof ApiError && error.fields.text) {
      throw new ApiError(error.status, error.fields.text);
    }
    throw error;
  }
}
