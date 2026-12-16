import { describe, expect, it } from "vitest";
import { depthOf, shortName } from "./card";

describe("depthOf", () => {
  it("counts the answered levels and finds the deepest one", () => {
    expect(depthOf({ surface: 2, orbit: 1, deep_dive: 0, abyss: 3 })).toEqual({ reached: [true, true, false, true], answered: 3, deepest: "abyss" });
  });

  it("has no deepest level without answers", () => {
    expect(depthOf({ surface: 0, orbit: 0, deep_dive: 0, abyss: 0 })).toEqual({ reached: [false, false, false, false], answered: 0, deepest: null });
  });
});

describe("shortName", () => {
  it("keeps the first letter and the next consonants", () => {
    expect(["Universo", "Matéria", "Tempo", "Mente", "Matemática", "História da ciência"].map(shortName)).toEqual(["Unv", "Mtr", "Tmp", "Mnt", "Mtm", "Hst"]);
  });
});
