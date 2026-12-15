import { describe, expect, it } from "vitest";
import { PAINTERS } from "./art";
import { QUEST_TYPES } from "./types";

function recordingContext() {
  const calls: string[] = [];
  const context = new Proxy(
    {},
    {
      get: (_, name) => (...args: unknown[]) => {
        calls.push(String(name));
        if (args.some((value) => typeof value === "number" && !Number.isFinite(value))) {
          throw new Error(`${String(name)} received ${args.join(", ")}`);
        }
      },
      set: () => true,
    },
  );
  return { context: context as CanvasRenderingContext2D, calls };
}

describe("PAINTERS", () => {
  it.each(QUEST_TYPES)("draws %s with finite coordinates at any moment", (type) => {
    for (const time of [0, 1, 1234.5]) {
      const { context, calls } = recordingContext();
      PAINTERS[type](context, 390, 700, time);
      expect(calls.length).toBeGreaterThan(10);
    }
  });
});
