import { describe, expect, it } from "vitest";
import { fitWithin } from "./image-upload";

describe("fitting an image before upload", () => {
  it("shrinks the longest side and keeps the shape", () => {
    expect(fitWithin(4000, 3000, 1600)).toEqual({ width: 1600, height: 1200 });
    expect(fitWithin(1000, 3000, 1600)).toEqual({ width: 533, height: 1600 });
  });

  it("never makes small images bigger", () => {
    expect(fitWithin(640, 480, 1600)).toEqual({ width: 640, height: 480 });
  });
});
