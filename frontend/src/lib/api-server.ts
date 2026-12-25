import "server-only";

import { cookies } from "next/headers";
import { cache } from "react";
import { toApiError } from "./api-error";
import type { RegistrationRules } from "./age";
import type { AgeCheckStatus, GuardianRequest, MediaReviewItem, MinorDetail, MinorSummary, MinorView } from "./guardian";
import { assembleDeck } from "./deck";
import type {
  Area,
  Author,
  AuthoredAnswer,
  CurrentUser,
  DailyQuestion,
  Deck,
  FeedPage,
  FeedTab,
  Lab,
  ModerationEntry,
  MutableNotification,
  NotificationPage,
  SiteSetting,
  TeamMember,
  Page,
  Person,
  PlannedDay,
  Profile,
  Quest,
  QuestSummary,
  QueueItem,
  Rituals,
  WeeklyAnswer,
} from "./types";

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
  if (response.status === 404 || response.status === 400 || response.status === 410 || response.status === 403) {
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

export const getAreas = cache(async (): Promise<Area[]> => {
  const response = await fetch(backendUrl + "/api/areas", { next: { revalidate: 3600 } });
  if (!response.ok) {
    throw await toApiError(response);
  }
  return response.json();
});

export function getFeed(tab: FeedTab): Promise<FeedPage> {
  return read(`/api/feed?tab=${tab}`);
}

export const getLab = cache((id: string) => readOrNull<Lab>(`/api/labs/${encodeURIComponent(id)}`));

export function getLiveLabs(): Promise<Lab[]> {
  return read<Lab[]>("/api/labs").catch(() => []);
}

export function getRituals(): Promise<Rituals> {
  return read<Rituals>("/api/rituals/today").catch(() => ({ daily: null, weekly: null }));
}

export function getDailyArchive(): Promise<DailyQuestion[]> {
  return read<DailyQuestion[]>("/api/rituals/daily").catch(() => []);
}

export function getWeeklyArchive(): Promise<WeeklyAnswer[]> {
  return read<WeeklyAnswer[]>("/api/rituals/weekly").catch(() => []);
}

export function getDailyPlan(): Promise<PlannedDay[]> {
  return read<PlannedDay[]>("/api/mod/daily");
}

export function getUpcomingLabs(): Promise<Lab[]> {
  return read<Lab[]>("/api/labs/upcoming").catch(() => []);
}

export function getReplays(): Promise<Lab[]> {
  return read<Lab[]>("/api/labs/replays").catch(() => []);
}

export const getProfile = cache((username: string) => readOrNull<Profile>(`/api/users/${encodeURIComponent(username)}`));

export function getAuthorQuests(username: string): Promise<Page<QuestSummary>> {
  return read(`/api/quests?author=${encodeURIComponent(username)}`);
}

export function getAuthorAnswers(username: string): Promise<Page<AuthoredAnswer>> {
  return read(`/api/users/${encodeURIComponent(username)}/contributions`);
}

export function getPeople(username: string, list: "followers" | "following"): Promise<Page<Person>> {
  return read(`/api/users/${encodeURIComponent(username)}/${list}`);
}

export async function isQuestRemoved(id: string): Promise<boolean> {
  const response = await get(`/api/quests/${encodeURIComponent(id)}`, true);
  return response.status === 410;
}

export async function isQuestPrivate(id: string): Promise<boolean> {
  const response = await get(`/api/quests/${encodeURIComponent(id)}`, true);
  return response.status === 403;
}

export async function getGuardianRequest(token: string): Promise<GuardianRequest | null> {
  const response = await get(`/api/auth/guardian?token=${encodeURIComponent(token)}`, false);
  return response.ok ? response.json() : null;
}

export function getRegistrationRules(): Promise<RegistrationRules> {
  return read<RegistrationRules>("/api/auth/registration-rules").catch(() => ({ minimumAge: 18, minorsEnabled: false, ageVerification: false, registrationOpen: true }));
}

export function getMyGuardian(): Promise<MinorView | null> {
  return read<MinorView>("/api/me/guardian").catch(() => null);
}

export function getAgeCheck(): Promise<AgeCheckStatus> {
  return read<AgeCheckStatus>("/api/me/age-check").catch(() => ({ available: false, verified: false, adult: null, pending: false }));
}

export function getGuardedMinors(): Promise<MinorSummary[]> {
  return read<MinorSummary[]>("/api/guardian/minors");
}

export function getGuardedMinor(username: string): Promise<MinorDetail | null> {
  return readOrNull<MinorDetail>(`/api/guardian/minors/${encodeURIComponent(username)}`);
}

export function getMediaReview(): Promise<MediaReviewItem[]> {
  return read<MediaReviewItem[]>("/api/mod/media").catch(() => []);
}

export function getFollowRequests(): Promise<Page<Person>> {
  return read<Page<Person>>("/api/me/follow-requests");
}

export function getBlockedPeople(): Promise<Author[]> {
  return read<Author[]>("/api/me/blocks").catch(() => []);
}

export function getModerationQueue(): Promise<QueueItem[]> {
  return read("/api/mod/reports");
}

export function getModerationHistory(): Promise<ModerationEntry[]> {
  return read("/api/mod/actions");
}

export function getTeam(): Promise<TeamMember[]> {
  return read("/api/mod/team");
}

export function getSiteSettings(): Promise<SiteSetting[]> {
  return read("/api/mod/settings");
}

export function getNotifications(): Promise<NotificationPage> {
  return read("/api/me/notifications");
}

export function getNotificationSettings(): Promise<{ muted: MutableNotification[] }> {
  return read("/api/me/notifications/settings");
}

export const getQuest = cache((id: string) => readOrNull<Quest>(`/api/quests/${encodeURIComponent(id)}`));

export function getQuests(area?: string): Promise<Page<QuestSummary>> {
  return read(`/api/quests${area ? `?area=${encodeURIComponent(area)}` : ""}`);
}

export const getQuestDeck = cache(async (id: string): Promise<Deck | null> => {
  const quest = await getQuest(id);
  return quest && assembleDeck(quest, read);
});

async function readPublic<T>(path: string): Promise<T | null> {
  try {
    const response = await fetch(backendUrl + path, { next: { revalidate: 300 } });
    return response.ok ? await response.json() : null;
  } catch {
    return null;
  }
}

export type Sitemap = { quests: { id: string; updatedAt: string }[]; people: { username: string; updatedAt: string }[] };

export function getSitemap(): Promise<Sitemap | null> {
  return readPublic<Sitemap>("/api/sitemap");
}

export function getPublicQuest(id: string): Promise<Quest | null> {
  return readPublic<Quest>(`/api/quests/${encodeURIComponent(id)}`);
}

export function getPublicProfile(username: string): Promise<Profile | null> {
  return readPublic<Profile>(`/api/users/${encodeURIComponent(username)}`);
}

export function getPublicAreas(): Promise<Area[] | null> {
  return readPublic<Area[]>("/api/areas");
}
