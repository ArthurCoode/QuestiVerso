import { beforeEach, describe, expect, it, vi } from "vitest";
import { ApiError } from "./api-error";
import { currentReaction, toggleReaction } from "./reaction-store";
import type { Contribution } from "./types";

const apiSend = vi.hoisted(() => vi.fn());
vi.mock("./api-client", () => ({ apiSend }));

let counter = 0;
function contribution(thinkCount: number, reactedByMe: boolean): Contribution {
  return {
    id: `c${counter++}`,
    depthLevel: "surface",
    angle: "analogy",
    body: "Uma resposta.",
    sources: [],
    author: { id: "a", username: "ana", displayName: "Ana" },
    thinkCount,
    reactedByMe,
    createdAt: "2026-12-01T00:00:00Z",
    editedAt: null,
  };
}

beforeEach(() => apiSend.mockReset());

describe("toggleReaction", () => {
  it("shows the change at once and keeps what the server answered", async () => {
    const answer = contribution(4, false);
    let resolve: (value: unknown) => void = () => {};
    apiSend.mockReturnValueOnce(new Promise((done) => (resolve = done)));

    const pending = toggleReaction(answer);
    expect(currentReaction(answer)).toEqual({ thinkCount: 5, reactedByMe: true });
    resolve({ thinkCount: 7, reactedByMe: true });

    expect(await pending).toBeNull();
    expect(apiSend).toHaveBeenCalledWith("PUT", `/api/contributions/${answer.id}/reaction`);
    expect(currentReaction(answer)).toEqual({ thinkCount: 7, reactedByMe: true });
  });

  it("removes the reaction with DELETE", async () => {
    const answer = contribution(3, true);
    apiSend.mockResolvedValueOnce({ thinkCount: 2, reactedByMe: false });
    await toggleReaction(answer);
    expect(apiSend).toHaveBeenCalledWith("DELETE", `/api/contributions/${answer.id}/reaction`);
  });

  it("goes back and explains when the server refuses", async () => {
    const answer = contribution(1, false);
    apiSend.mockRejectedValueOnce(new ApiError(403, "Você não tem permissão para isso"));

    expect(await toggleReaction(answer)).toBe("Você não tem permissão para isso");
    expect(currentReaction(answer)).toEqual({ thinkCount: 1, reactedByMe: false });
  });
});
