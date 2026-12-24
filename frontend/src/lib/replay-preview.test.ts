import { describe, expect, it } from "vitest";
import { compress } from "./replay-preview";

describe("compress", () => {
  it("keeps short replays as they are and squeezes long ones into the preview", () => {
    expect(compress([0, 500, 1200], 8000)).toEqual([0, 500, 1200]);
    expect(compress([0, 10_000, 40_000], 8000)).toEqual([0, 2000, 8000]);
    expect(compress([], 8000)).toEqual([]);
  });
});
