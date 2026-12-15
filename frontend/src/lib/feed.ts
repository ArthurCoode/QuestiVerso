import { DEPTH_LEVELS, type DepthLevel } from "./types";

export const WORMHOLE_SLIDE = DEPTH_LEVELS.length + 1;
export const SLIDES = WORMHOLE_SLIDE + 1;
const PRELOAD_DISTANCE = 3;

export function snapIndex(offset: number, size: number, count: number): number {
  if (size <= 0 || count <= 0) {
    return 0;
  }
  return Math.min(count - 1, Math.max(0, Math.round(offset / size)));
}

export function levelAt(slide: number): DepthLevel | null {
  return slide > 0 ? (DEPTH_LEVELS[slide - 1] ?? null) : null;
}

export function slideOf(level: DepthLevel): number {
  return DEPTH_LEVELS.indexOf(level) + 1;
}

export function shouldLoadMore(current: number, loaded: number): boolean {
  return loaded - 1 - current < PRELOAD_DISTANCE;
}

export function totalAnswers(counts: Record<DepthLevel, number>): number {
  return DEPTH_LEVELS.reduce((sum, level) => sum + counts[level], 0);
}

export function initialOf(name: string): string {
  return Array.from(name.trim())[0]?.toLocaleUpperCase("pt-BR") ?? "?";
}

const TONES = ["amber", "blue", "chalk", "slate"] as const;

export function toneOf(name: string): (typeof TONES)[number] {
  let hash = 0;
  for (const char of name) {
    hash = (hash * 31 + (char.codePointAt(0) ?? 0)) | 0;
  }
  return TONES[Math.abs(hash) % TONES.length] ?? "slate";
}
