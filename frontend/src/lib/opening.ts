export const OPENING_COOKIE = "qv_abertura";

export const TIMES = { arrive: 3.85, ring: 3.9, ringEnd: 4.7, reveal: 5.0, revealEnd: 5.95, end: 6.3 } as const;

export const CALM_END = 1.6;

export const TARGET = { x: 0.21, y: -0.11 } as const;

export const DOT = (47.56 + 8) / 80;

export const clamp = (value: number, min: number, max: number) => Math.min(max, Math.max(min, value));

export const lerp = (from: number, to: number, amount: number) => from + (to - from) * amount;

export function smooth(from: number, to: number, value: number): number {
  const t = clamp((value - from) / (to - from), 0, 1);
  return t * t * (3 - 2 * t);
}

export const inOut = (t: number) => (t < 0.5 ? 4 * t * t * t : 1 - Math.pow(-2 * t + 2, 3) / 2);

export const outCubic = (t: number) => 1 - Math.pow(1 - t, 3);

export function speed(t: number): number {
  return Math.max(0, 0.12 + 2.6 * smooth(0.8, 2.6, t) - 2.7 * smooth(2.85, 3.85, t)) + 0.02;
}

const STEP = 1 / 240;
const MAX_T = 10;
let travel: Float32Array | null = null;

function travelTable(): Float32Array {
  if (!travel) {
    travel = new Float32Array(Math.ceil(MAX_T / STEP) + 2);
    for (let i = 1; i < travel.length; i++) {
      travel[i] = travel[i - 1]! + speed((i - 0.5) * STEP) * STEP;
    }
  }
  return travel;
}

export function zoomAt(t: number): number {
  const table = travelTable();
  const position = clamp(t, 0, MAX_T) / STEP;
  const index = Math.floor(position);
  return lerp(table[index]!, table[Math.min(index + 1, table.length - 1)]!, position - index);
}

export type Camera = { zoom: number; camX: number; camY: number; x: number; y: number };

export function cameraAt(t: number, width: number, height: number): Camera {
  const zoom = zoomAt(t);
  const follow = 1 - Math.exp(-1.6 * zoom);
  const pull = Math.exp(-0.6 * zoom);
  return {
    zoom,
    camX: TARGET.x * follow,
    camY: TARGET.y * follow,
    x: width / 2 + TARGET.x * pull * height,
    y: height / 2 - TARGET.y * pull * height,
  };
}
