export const PREVIEW_DURATION = 8000;

export function compress(times: number[], target: number = PREVIEW_DURATION): number[] {
  const total = times[times.length - 1] ?? 0;
  if (total <= target) {
    return times;
  }
  return times.map((time) => Math.round((time / total) * target));
}

export function wrapText(text: string, perLine: number, maxLines: number): string[] {
  const lines: string[] = [];
  for (const raw of text.replace(/\s+/g, " ").trim().split(" ").filter(Boolean)) {
    const word = raw.length > perLine ? `${raw.slice(0, perLine - 1)}…` : raw;
    const last = lines[lines.length - 1];
    if (last !== undefined && last.length + 1 + word.length <= perLine) {
      lines[lines.length - 1] = `${last} ${word}`;
    } else {
      lines.push(word);
    }
  }
  if (lines.length <= maxLines) {
    return lines;
  }
  const kept = lines.slice(0, maxLines);
  const end = kept[maxLines - 1] ?? "";
  kept[maxLines - 1] = `${end.length >= perLine ? end.slice(0, perLine - 1) : end.replace(/…$/, "")}…`;
  return kept;
}
