import { describe, expect, it, vi } from "vitest";
import { assembleDeck } from "./deck";
import type { Quest } from "./types";

const quest = {
  id: "q1",
  title: "Por que o céu é azul?",
  image: null,
  imageAlt: null,
  imageReviewing: false,
  video: null,
  type: "how_why",
  areas: [],
  author: { id: "a", username: "ana", displayName: "Ana" },
  createdAt: "2026-12-01T00:00:00Z",
  editedAt: null,
  context: null,
  contributionCounts: { surface: 2, orbit: 0, deep_dive: 1, abyss: 0 },
} satisfies Quest;

describe("assembleDeck", () => {
  it("asks only for the levels that have answers and keeps the best one of each", async () => {
    const read = vi.fn(async (path: string) => ({ items: [{ id: path }], nextCursor: null }));

    const deck = await assembleDeck(quest, read as never);

    expect(read).toHaveBeenCalledTimes(2);
    expect(deck.top.surface).toEqual({ id: "/api/quests/q1/contributions?level=surface" });
    expect(deck.top.orbit).toBeNull();
    expect(deck.top.deep_dive).toEqual({ id: "/api/quests/q1/contributions?level=deep_dive" });
    expect(deck.top.abyss).toBeNull();
  });

  it("treats a level emptied in the meantime as empty", async () => {
    const read = vi.fn(async () => ({ items: [], nextCursor: null }));
    const deck = await assembleDeck(quest, read as never);
    expect(deck.top.surface).toBeNull();
  });
});
