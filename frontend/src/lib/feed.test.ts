import { describe, expect, it } from "vitest";
import { initialOf, levelAt, shouldLoadMore, slideOf, snapIndex, toneOf, totalAnswers } from "./feed";

describe("snapIndex", () => {
  it("rounds to the nearest item and stays inside the list", () => {
    expect(snapIndex(0, 700, 5)).toBe(0);
    expect(snapIndex(1049, 700, 5)).toBe(1);
    expect(snapIndex(1051, 700, 5)).toBe(2);
    expect(snapIndex(99999, 700, 5)).toBe(4);
    expect(snapIndex(-30, 700, 5)).toBe(0);
  });

  it("survives a list or a box without size", () => {
    expect(snapIndex(100, 0, 5)).toBe(0);
    expect(snapIndex(100, 700, 0)).toBe(0);
  });
});

describe("levels and slides", () => {
  it("puts the cover before the four levels", () => {
    expect(levelAt(0)).toBeNull();
    expect(levelAt(1)).toBe("surface");
    expect(levelAt(4)).toBe("abyss");
    expect(levelAt(5)).toBeNull();
    expect(slideOf("deep_dive")).toBe(3);
  });
});

describe("shouldLoadMore", () => {
  it("asks for more quests a few screens before the end", () => {
    expect(shouldLoadMore(0, 20)).toBe(false);
    expect(shouldLoadMore(16, 20)).toBe(false);
    expect(shouldLoadMore(17, 20)).toBe(true);
    expect(shouldLoadMore(0, 1)).toBe(true);
  });
});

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
