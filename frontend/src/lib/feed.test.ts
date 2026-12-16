import { describe, expect, it } from "vitest";
import { initialOf, toneOf, totalAnswers } from "./feed";

describe("totalAnswers", () => {
  it("adds every level", () => {
    expect(totalAnswers({ surface: 3, orbit: 0, deep_dive: 2, abyss: 1 })).toBe(6);
  });
});

describe("avatars", () => {
  it("uses the first letter, even when it is accented or an emoji", () => {
    expect(initialOf("  ícaro")).toBe("Í");
    expect(initialOf("🙂 Ana")).toBe("🙂");
    expect(initialOf("")).toBe("?");
  });

  it("keeps the same color for the same name", () => {
    expect(toneOf("Marina Duarte")).toBe(toneOf("Marina Duarte"));
  });
});
