import { useSyncExternalStore } from "react";
import { apiSend } from "./api-client";
import { ApiError } from "./api-error";
import type { Contribution, Reaction } from "./types";

const overrides = new Map<string, Reaction>();
const listeners = new Set<() => void>();

function publish(id: string, reaction: Reaction) {
  overrides.set(id, reaction);
  listeners.forEach((listener) => listener());
}

function subscribe(listener: () => void) {
  listeners.add(listener);
  return () => {
    listeners.delete(listener);
  };
}

export function currentReaction(contribution: Contribution): Reaction {
  return overrides.get(contribution.id) ?? { thinkCount: contribution.thinkCount, reactedByMe: contribution.reactedByMe };
}

export function useReaction(contribution: Contribution): Reaction {
  const override = useSyncExternalStore(
    subscribe,
    () => overrides.get(contribution.id),
    () => undefined,
  );
  return override ?? { thinkCount: contribution.thinkCount, reactedByMe: contribution.reactedByMe };
}

export async function toggleReaction(contribution: Contribution): Promise<string | null> {
  const previous = currentReaction(contribution);
  const reacting = !previous.reactedByMe;
  publish(contribution.id, { thinkCount: previous.thinkCount + (reacting ? 1 : -1), reactedByMe: reacting });
  try {
    const confirmed = await apiSend<Reaction>(reacting ? "PUT" : "DELETE", `/api/contributions/${contribution.id}/reaction`);
    publish(contribution.id, confirmed);
    return null;
  } catch (error) {
    publish(contribution.id, previous);
    return error instanceof ApiError ? error.message : "Não foi possível reagir.";
  }
}
