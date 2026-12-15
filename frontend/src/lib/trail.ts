import { useSyncExternalStore } from "react";
import type { QuestRef } from "./types";

const KEY = "questiverso:caminho";
const MAX_STEPS = 12;

export type Step = Pick<QuestRef, "id" | "title">;

const listeners = new Set<() => void>();
let cached: { raw: string | null; steps: Step[] } = { raw: null, steps: [] };

function storage(): Storage | null {
  try {
    return typeof window === "undefined" ? null : window.sessionStorage;
  } catch {
    return null;
  }
}

export function readTrail(): Step[] {
  const raw = storage()?.getItem(KEY) ?? null;
  if (raw !== cached.raw) {
    cached = { raw, steps: parse(raw) };
  }
  return cached.steps;
}

function parse(raw: string | null): Step[] {
  if (!raw) {
    return [];
  }
  try {
    const value: unknown = JSON.parse(raw);
    return Array.isArray(value)
      ? value.filter((step): step is Step => typeof step?.id === "string" && typeof step?.title === "string")
      : [];
  } catch {
    return [];
  }
}

export function nextTrail(trail: Step[], from: Step, to: Step): Step[] {
  const start = trail.findIndex((step) => step.id === from.id);
  const base = start === -1 ? [from] : trail.slice(0, start + 1);
  const back = base.findIndex((step) => step.id === to.id);
  const steps = back === -1 ? [...base, to] : base.slice(0, back + 1);
  return steps.slice(-MAX_STEPS);
}

export function jump(from: Step, to: Step): void {
  const store = storage();
  if (!store) {
    return;
  }
  try {
    store.setItem(KEY, JSON.stringify(nextTrail(readTrail(), from, to)));
  } catch {
    return;
  }
  listeners.forEach((listener) => listener());
}

function subscribe(listener: () => void) {
  listeners.add(listener);
  return () => {
    listeners.delete(listener);
  };
}

const EMPTY: Step[] = [];

export function useTrail(): Step[] {
  return useSyncExternalStore(subscribe, readTrail, () => EMPTY);
}
