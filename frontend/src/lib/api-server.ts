import "server-only";

import { cookies } from "next/headers";
import { cache } from "react";
import { toApiError } from "./api-error";
import type { Area, Contribution, CurrentUser, DepthLevel, Page, Quest, QuestSummary, QuestType } from "./types";

const backendUrl = process.env.BACKEND_URL ?? "http://localhost:8080";
const SESSION_COOKIE = "SESSION";

async function get(path: string, withSession: boolean): Promise<Response> {
  const session = withSession ? (await cookies()).get(SESSION_COOKIE)?.value : undefined;
  const response = await fetch(backendUrl + path, {
    cache: "no-store",
    headers: session ? { Cookie: `${SESSION_COOKIE}=${session}` } : {},
  });
  const sessionWasRefused = session !== undefined && (response.status === 401 || response.status === 403);
  return sessionWasRefused ? get(path, false) : response;
}

async function read<T>(path: string): Promise<T> {
  const response = await get(path, true);
  if (!response.ok) {
    throw await toApiError(response);
  }
  return response.json();
}

async function readOrNull<T>(path: string): Promise<T | null> {
  const response = await get(path, true);
  if (response.status === 404 || response.status === 400) {
    return null;
  }
  if (!response.ok) {
    throw await toApiError(response);
  }
  return response.json();
}

export const getCurrentUser = cache(async (): Promise<CurrentUser | null> => {
  if (!(await cookies()).has(SESSION_COOKIE)) {
    return null;
  }
  try {
    const response = await get("/api/me", true);
    return response.ok ? await response.json() : null;
  } catch {
    return null;
  }
});

export const getAreas = cache(() => read<Area[]>("/api/areas"));

export const getQuest = cache((id: string) => readOrNull<Quest>(`/api/quests/${encodeURIComponent(id)}`));

export function getQuests(filters: { area?: string; type?: QuestType }): Promise<Page<QuestSummary>> {
  return read(`/api/quests?${questQuery(filters)}`);
}

export function getContributions(questId: string, level: DepthLevel): Promise<Page<Contribution>> {
  return read(`/api/quests/${encodeURIComponent(questId)}/contributions?level=${level}`);
}

function questQuery(filters: { area?: string; type?: QuestType }): string {
  return new URLSearchParams(Object.entries(filters).filter(([, value]) => value !== undefined) as [string, string][]).toString();
}
