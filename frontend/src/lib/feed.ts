import { DEPTH_LEVELS, type DepthLevel } from "./types";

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
