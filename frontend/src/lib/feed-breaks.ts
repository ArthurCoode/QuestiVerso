export const BREAK_EVERY = 5;

export type Break = { kind: "fact" | "lab" | "replay"; index: number };

export function breakAfter(position: number, seed: number, facts: number, labs: number, replays = 0): Break | null {
  if ((position + 1) % BREAK_EVERY !== 0 || facts === 0) {
    return null;
  }
  const slot = (position + 1) / BREAK_EVERY - 1;
  const cycle: Break["kind"][] = ["fact"];
  if (labs > 0) {
    cycle.push("lab");
  }
  if (replays > 0) {
    cycle.push("replay");
  }
  const kind = cycle[slot % cycle.length] ?? "fact";
  const turn = Math.floor(slot / cycle.length);
  if (kind === "lab") {
    return { kind, index: turn % labs };
  }
  if (kind === "replay") {
    return { kind, index: turn % replays };
  }
  return { kind, index: (((seed * 7 + turn) % facts) + facts) % facts };
}

export function daySeed(now: number = Date.now()): number {
  return Math.floor(now / 86_400_000);
}
