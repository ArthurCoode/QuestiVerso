import type { QuestType } from "./types";

export type QuestDraft = { title: string; context: string; withContext: boolean; type: QuestType | null; areas: string[] };

const PREFIX = "questiverso:rascunho-quest:";

function storage(): Storage | null {
  try {
    return typeof window === "undefined" ? null : window.localStorage;
  } catch {
    return null;
  }
}

export function readQuestDraft(authorId: string): QuestDraft | null {
  const raw = storage()?.getItem(PREFIX + authorId);
  if (!raw) {
    return null;
  }
  try {
    const value = JSON.parse(raw) as Partial<QuestDraft>;
    if (typeof value.title !== "string" || typeof value.context !== "string") {
      return null;
    }
    return {
      title: value.title,
      context: value.context,
      withContext: Boolean(value.withContext),
      type: typeof value.type === "string" ? (value.type as QuestType) : null,
      areas: Array.isArray(value.areas) ? value.areas.filter((area): area is string => typeof area === "string") : [],
    };
  } catch {
    return null;
  }
}

export function saveQuestDraft(authorId: string, draft: QuestDraft) {
  const empty = !draft.title.trim() && !draft.context.trim() && draft.type === null && draft.areas.length === 0;
  try {
    if (empty) {
      storage()?.removeItem(PREFIX + authorId);
    } else {
      storage()?.setItem(PREFIX + authorId, JSON.stringify(draft));
    }
  } catch {
    return;
  }
}

export function clearQuestDraft(authorId: string) {
  try {
    storage()?.removeItem(PREFIX + authorId);
  } catch {
    return;
  }
}
