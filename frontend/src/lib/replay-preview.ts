export const PREVIEW_DURATION = 8000;

export function compress(times: number[], target: number = PREVIEW_DURATION): number[] {
  const total = times[times.length - 1] ?? 0;
  if (total <= target) {
    return times;
  }
  return times.map((time) => Math.round((time / total) * target));
}
