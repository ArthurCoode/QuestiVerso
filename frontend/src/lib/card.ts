import { DEPTH_LEVELS, type Contribution, type DepthLevel } from "./types";

export type Depth = { reached: boolean[]; answered: number; deepest: DepthLevel | null };

export function depthOf(counts: Record<DepthLevel, number>): Depth {
  const reached = DEPTH_LEVELS.map((level) => counts[level] > 0);
  const deepest = [...DEPTH_LEVELS].reverse().find((level) => counts[level] > 0) ?? null;
  return { reached, answered: reached.filter(Boolean).length, deepest };
}

const VOWELS = /[aeiouáàâãéêíóôõúü]/i;

export function shortName(name: string): string {
  const word = name.trim().split(/\s+/)[0] ?? "";
  const first = word.charAt(0).toUpperCase();
  const rest = [...word.slice(1)].filter((letter) => !VOWELS.test(letter)).join("").toLowerCase();
  return (first + rest).slice(0, 3);
}

export function bestOf(top: Partial<Record<DepthLevel, Contribution | null>> | null | undefined): Contribution | null {
  if (!top) {
    return null;
  }
  for (const level of DEPTH_LEVELS) {
    const found = top[level];
    if (found) {
      return found;
    }
  }
  return null;
}
