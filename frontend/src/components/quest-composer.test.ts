import { describe, expect, it } from "vitest";
import { missingOf, pictureOf } from "./quest-composer";

describe("missingOf", () => {
  it("lists everything a new quest still needs", () => {
    expect(missingOf("Curta?", null, [])).toEqual(["a pergunta (10+ caracteres)", "o tipo", "1 a 3 áreas"]);
  });

  it("ignores spaces around the question", () => {
    expect(missingOf("   curta     ", "paradox", ["tempo"])).toEqual(["a pergunta (10+ caracteres)"]);
  });

  it("is empty when the quest is ready", () => {
    expect(missingOf("Por que o céu é azul?", "how_why", ["universo"])).toEqual([]);
  });
});

describe("pictureOf", () => {
  it("reads the image id from its address", () => {
    expect(pictureOf("/api/media/0193-abc")).toEqual({ id: "0193-abc", url: "/api/media/0193-abc" });
  });

  it("has no picture without an image", () => {
    expect(pictureOf(null)).toBeNull();
    expect(pictureOf(undefined)).toBeNull();
  });
});
