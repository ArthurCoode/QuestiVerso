export const BREAK_EVERY = 5;

export type Break = { kind: "fact"; index: number } | { kind: "lab"; index: number };

export function breakAfter(position: number, seed: number, facts: number, labs: number): Break | null {
  if ((position + 1) % BREAK_EVERY !== 0 || facts === 0) {
    return null;
  }
  const slot = (position + 1) / BREAK_EVERY - 1;
  if (labs > 0 && slot % 2 === 1) {
    return { kind: "lab", index: Math.floor(slot / 2) % labs };
  }
  const factSlot = labs > 0 ? Math.floor(slot / 2) : slot;
  return { kind: "fact", index: (((seed * 7 + factSlot) % facts) + facts) % facts };
}

export function daySeed(now: number = Date.now()): number {
  return Math.floor(now / 86_400_000);
}
