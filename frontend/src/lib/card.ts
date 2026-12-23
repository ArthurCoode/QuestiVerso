import { DEPTH_LEVELS, type Contribution, type DepthLevel } from "./types";

export type Depth = { reached: boolean[]; answered: number; deepest: DepthLevel | null; shallowest: DepthLevel | null };

export function depthOf(counts: Record<DepthLevel, number>): Depth {
  const reached = DEPTH_LEVELS.map((level) => counts[level] > 0);
  const deepest = [...DEPTH_LEVELS].reverse().find((level) => counts[level] > 0) ?? null;
  const shallowest = DEPTH_LEVELS.find((level) => counts[level] > 0) ?? null;
  return { reached, answered: reached.filter(Boolean).length, deepest, shallowest };
}

const VOWELS = /[aeiouáàâãéêíóôõúü]/i;

const LINKS = new Set(["da", "de", "do", "das", "dos", "e"]);

export function shortName(name: string): string {
  const words = name.trim().split(/\s+/).filter((word) => word && !LINKS.has(word.toLowerCase()));
  const word = words[0] ?? "";
  const first = word.charAt(0).toUpperCase();
  if (words.length > 1) {
    const last = words[words.length - 1] ?? "";
    return first + last.charAt(0).toUpperCase() + last.charAt(1).toLowerCase();
  }
  const rest = [...word.slice(1)].filter((letter) => !VOWELS.test(letter)).join("").toLowerCase();
  return (first + rest).slice(0, 3);
}

export function bestOf(top: Partial<Record<DepthLevel, Contribution | null>> | null | undefined, prefer?: DepthLevel | null): Contribution | null {
  if (!top) {
    return null;
  }
  const preferred = prefer ? top[prefer] : null;
  if (preferred) {
    return preferred;
  }
  for (const level of DEPTH_LEVELS) {
    const found = top[level];
    if (found) {
      return found;
    }
  }
  return null;
}
