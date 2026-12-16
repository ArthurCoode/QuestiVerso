import { useEffect, useMemo, useSyncExternalStore } from "react";
import { apiGet } from "./api-client";
import { ApiError } from "./api-error";
import { assembleDeck } from "./deck";
import type { Deck, Quest } from "./types";

export type DeckState = { status: "loading" } | { status: "ready"; deck: Deck } | { status: "error"; message: string };

const states = new Map<string, DeckState>();
const inFlight = new Set<string>();
const listeners = new Set<() => void>();

function publish(id: string, state: DeckState) {
  states.set(id, state);
  listeners.forEach((listener) => listener());
}

function subscribe(listener: () => void) {
  listeners.add(listener);
  return () => {
    listeners.delete(listener);
  };
}

export function seedDeck(deck: Deck): void {
  if (states.get(deck.quest.id)?.status !== "ready") {
    publish(deck.quest.id, { status: "ready", deck });
  }
}

export function forgetDeck(id: string): void {
  if (states.delete(id)) {
    listeners.forEach((listener) => listener());
  }
}

export async function loadDeck(id: string, refresh = false): Promise<void> {
  const current = states.get(id);
  if (inFlight.has(id) || (!refresh && current && current.status !== "error")) {
    return;
  }
  inFlight.add(id);
  if (!refresh && current?.status !== "ready") {
    publish(id, { status: "loading" });
  }
  try {
    const quest = await apiGet<Quest>(`/api/quests/${encodeURIComponent(id)}`);
    publish(id, { status: "ready", deck: await assembleDeck(quest, apiGet) });
  } catch (error) {
    const message = error instanceof ApiError ? error.message : "Não conseguimos carregar as respostas.";
    publish(id, current?.status === "ready" ? current : { status: "error", message });
  } finally {
    inFlight.delete(id);
  }
}

export function useDeck(id: string, enabled: boolean, initial?: Deck): DeckState | undefined {
  const state = useSyncExternalStore(
    subscribe,
    () => states.get(id),
    () => undefined,
  );
  const seeded = useMemo<DeckState | undefined>(() => (initial ? { status: "ready", deck: initial } : undefined), [initial]);

  useEffect(() => {
    if (enabled && !initial) {
      loadDeck(id);
    }
  }, [id, enabled, initial]);

  return state ?? seeded;
}
