import { describe, expect, it } from "vitest";
import { cameraAt, speed, TIMES, zoomAt } from "./opening";

describe("opening camera", () => {
  it("starts slow, reaches warp speed and almost stops on arrival", () => {
    expect(speed(0)).toBeLessThan(0.2);
    expect(speed(2.7)).toBeGreaterThan(2.5);
    expect(speed(TIMES.arrive)).toBeLessThan(0.1);
  });

  it("only moves forward", () => {
    let last = -1;
    for (let t = 0; t <= TIMES.end; t += 0.1) {
      const zoom = zoomAt(t);
      expect(zoom).toBeGreaterThan(last);
      last = zoom;
    }
  });

  it("starts with the galaxy off center and ends with the star in the middle", () => {
    const start = cameraAt(0, 1000, 800);
    const end = cameraAt(TIMES.arrive, 1000, 800);
    expect(start.x - 500).toBeGreaterThan(100);
    expect(Math.abs(end.x - 500)).toBeLessThan(10);
    expect(Math.abs(end.y - 400)).toBeLessThan(10);
  });
});
