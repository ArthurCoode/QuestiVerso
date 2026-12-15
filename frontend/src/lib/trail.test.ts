import { describe, expect, it } from "vitest";
import { nextTrail } from "./trail";

const zero = { id: "0", title: "O zero" };
const nothing = { id: "1", title: "O nada" };
const vacuum = { id: "2", title: "O vácuo" };
const matter = { id: "3", title: "A matéria" };

describe("nextTrail", () => {
  it("starts a new path when the jump does not continue the current one", () => {
    expect(nextTrail([vacuum, matter], zero, nothing)).toEqual([zero, nothing]);
  });

  it("goes on from where the person is, dropping what came after", () => {
    expect(nextTrail([zero, nothing, vacuum], nothing, matter)).toEqual([zero, nothing, matter]);
  });

  it("goes back instead of repeating a quest already on the path", () => {
    expect(nextTrail([zero, nothing, vacuum], vacuum, zero)).toEqual([zero]);
  });

  it("keeps only the last twelve steps", () => {
    const long = Array.from({ length: 12 }, (_, index) => ({ id: `q${index}`, title: `Quest ${index}` }));
    const result = nextTrail(long, long[11]!, zero);
    expect(result).toHaveLength(12);
    expect(result[0]).toEqual(long[1]);
    expect(result.at(-1)).toEqual(zero);
  });
});
