import { describe, expect, it } from "vitest";
import { bestOf, depthOf, shortName } from "./card";
import type { Contribution } from "./types";

describe("depthOf", () => {
  it("counts the answered levels and finds the deepest one", () => {
    expect(depthOf({ surface: 2, orbit: 1, deep_dive: 0, abyss: 3 })).toEqual({ reached: [true, true, false, true], answered: 3, deepest: "abyss", shallowest: "surface" });
  });

  it("has no deepest level without answers", () => {
    expect(depthOf({ surface: 0, orbit: 0, deep_dive: 0, abyss: 0 })).toEqual({ reached: [false, false, false, false], answered: 0, deepest: null, shallowest: null });
  });

  it("finds the shallowest answered level", () => {
    expect(depthOf({ surface: 0, orbit: 0, deep_dive: 2, abyss: 1 }).shallowest).toBe("deep_dive");
  });
});

describe("bestOf", () => {
  const answer = (id: string) => ({ id }) as Contribution;

  it("shows the shallowest answer by default", () => {
    expect(bestOf({ surface: answer("s"), deep_dive: answer("d") })?.id).toBe("s");
  });

  it("shows the answer of the level the card talks about", () => {
    expect(bestOf({ surface: answer("s"), deep_dive: answer("d") }, "deep_dive")?.id).toBe("d");
    expect(bestOf({ surface: answer("s") }, "abyss")?.id).toBe("s");
  });
});

describe("shortName", () => {
  it("keeps the first letter and the next consonants", () => {
    expect(["Universo", "Matéria", "Tempo", "Mente", "Matemática", "História"].map(shortName)).toEqual(["Unv", "Mtr", "Tmp", "Mnt", "Mtm", "Hst"]);
  });

  it("joins the first and the last word of longer names", () => {
    expect(shortName("História da ciência")).toBe("HCi");
  });

  it("gives every area its own short name", () => {
    const areas = ["Astronomia", "Biologia", "Ciência", "Computação", "Cosmologia", "Epistemologia", "Evolução", "Filosofia", "Física", "História",
      "História da ciência", "Matemática", "Matéria", "Mente", "Neurociência", "Química", "Relatividade", "Tecnologia", "Tempo", "Universo"];
    expect(new Set(areas.map(shortName)).size).toBe(areas.length);
  });
});
