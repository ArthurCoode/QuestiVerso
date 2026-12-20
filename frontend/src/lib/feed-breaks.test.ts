import { describe, expect, it } from "vitest";
import { FACTS } from "./facts";
import { breakAfter } from "./feed-breaks";

describe("breakAfter", () => {
  it("only breaks after every fifth quest", () => {
    expect([0, 1, 2, 3, 5, 8].map((position) => breakAfter(position, 0, 24, 0))).toEqual([null, null, null, null, null, null]);
    expect(breakAfter(4, 0, 24, 0)).toEqual({ kind: "fact", index: 0 });
    expect(breakAfter(9, 0, 24, 0)).toEqual({ kind: "fact", index: 1 });
  });

  it("alternates facts and live labs when there are labs", () => {
    const kinds = [4, 9, 14, 19, 24].map((position) => breakAfter(position, 3, 24, 2));
    expect(kinds).toEqual([
      { kind: "fact", index: 21 },
      { kind: "lab", index: 0 },
      { kind: "fact", index: 22 },
      { kind: "lab", index: 1 },
      { kind: "fact", index: 23 },
    ]);
  });

  it("brings replays into the rotation after live labs", () => {
    const kinds = [4, 9, 14, 19, 24, 29].map((position) => breakAfter(position, 0, 24, 1, 2));
    expect(kinds).toEqual([
      { kind: "fact", index: 0 },
      { kind: "lab", index: 0 },
      { kind: "replay", index: 0 },
      { kind: "fact", index: 1 },
      { kind: "lab", index: 0 },
      { kind: "replay", index: 1 },
    ]);
    expect(breakAfter(9, 0, 24, 0, 1)).toEqual({ kind: "replay", index: 0 });
  });

  it("does not repeat a fact before going through the list", () => {
    const seen = Array.from({ length: 24 }, (_, slot) => breakAfter(slot * 5 + 4, 11, 24, 0)?.index);
    expect(new Set(seen).size).toBe(24);
  });
});

describe("FACTS", () => {
  it("covers every area with a question short enough to become a quest", () => {
    expect(new Set(FACTS.map((fact) => fact.area))).toEqual(new Set(["universo", "materia", "tempo", "mente", "matematica", "historia-ciencia"]));
    expect(FACTS.every((fact) => fact.question.length <= 140 && fact.question.endsWith("?"))).toBe(true);
  });
});
