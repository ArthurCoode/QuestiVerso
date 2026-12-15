import { useEffect, useSyncExternalStore } from "react";
import { apiGet } from "./api-client";
import { ApiError } from "./api-error";
import type { Links, QuestMap } from "./types";

export type LinksState =
  | { status: "loading" }
  | { status: "ready"; links: Links; nearby: QuestMap["nodes"] }
  | { status: "error"; message: string };

const states = new Map<string, LinksState>();
const inFlight = new Set<string>();
const listeners = new Set<() => void>();

function publish(id: string, state: LinksState) {
  states.set(id, state);
  listeners.forEach((listener) => listener());
}

function subscribe(listener: () => void) {
  listeners.add(listener);
  return () => {
    listeners.delete(listener);
  };
}

export async function loadLinks(id: string, refresh = false): Promise<void> {
  const current = states.get(id);
  if (inFlight.has(id) || (!refresh && current && current.status !== "error")) {
    return;
  }
  inFlight.add(id);
  if (current?.status !== "ready") {
    publish(id, { status: "loading" });
  }
  try {
    const quest = encodeURIComponent(id);
    const [links, map] = await Promise.all([
      apiGet<Links>(`/api/quests/${quest}/links`),
      apiGet<QuestMap>(`/api/quests/${quest}/map?depth=2`),
    ]);
    publish(id, { status: "ready", links, nearby: map.nodes.filter((node) => node.distance === 2) });
  } catch (error) {
    publish(id, { status: "error", message: error instanceof ApiError ? error.message : "Não foi possível carregar os buracos de minhoca." });
  } finally {
    inFlight.delete(id);
  }
}

export function forgetLinks(ids: string[]): void {
  if (ids.map((id) => states.delete(id)).some(Boolean)) {
    listeners.forEach((listener) => listener());
  }
}

export function useLinks(id: string, active: boolean): LinksState | undefined {
  useEffect(() => {
    if (active) {
      void loadLinks(id);
    }
  }, [id, active]);
  return useSyncExternalStore(
    subscribe,
    () => states.get(id),
    () => undefined,
  );
}
