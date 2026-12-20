import { describe, expect, it } from "vitest";
import { compress, wrapText } from "./replay-preview";

describe("compress", () => {
  it("keeps short replays as they are and squeezes long ones into the preview", () => {
    expect(compress([0, 500, 1200], 8000)).toEqual([0, 500, 1200]);
    expect(compress([0, 10_000, 40_000], 8000)).toEqual([0, 2000, 8000]);
    expect(compress([], 8000)).toEqual([]);
  });
});

describe("wrapText", () => {
  it("breaks text into lines and marks what was cut", () => {
    expect(wrapText("o tempo é uma ilusão", 10, 3)).toEqual(["o tempo é", "uma ilusão"]);
    expect(wrapText("um dois tres quatro cinco seis", 9, 2)).toEqual(["um dois", "tres…"]);
    expect(wrapText("   ", 10, 3)).toEqual([]);
  });
});
