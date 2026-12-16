export const MAX_GAP = 3000;
export const GAP_STANDS_FOR = 1000;

export type Timeline = { times: number[]; duration: number };

export function timeline(at: number[]): Timeline {
  const times: number[] = [];
  let clock = 0;
  at.forEach((moment, index) => {
    if (index > 0) {
      const gap = Math.max(0, moment - (at[index - 1] ?? moment));
      clock += gap > MAX_GAP ? GAP_STANDS_FOR : gap;
    }
    times.push(clock);
  });
  return { times, duration: clock };
}

export function appliedAt(times: number[], position: number): number {
  let low = 0;
  let high = times.length;
  while (low < high) {
    const middle = (low + high) >> 1;
    if ((times[middle] ?? Infinity) <= position) {
      low = middle + 1;
    } else {
      high = middle;
    }
  }
  return low;
}

export function clock(ms: number): string {
  const seconds = Math.floor(Math.max(0, ms) / 1000);
  return `${Math.floor(seconds / 60)}:${String(seconds % 60).padStart(2, "0")}`;
}
