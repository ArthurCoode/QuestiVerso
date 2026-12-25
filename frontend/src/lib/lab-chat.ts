import type { LabRecord } from "./lab-protocol";

export const MAX_MESSAGE_TEXT = 1000;

export type ChatMessage = {
  id: string;
  by: string;
  text: string;
  at: number;
  replyTo: string | null;
  thinkers: string[];
};

export type ChatSnapshot = { messages: ChatMessage[]; pinned: string | null };

export const EMPTY_CHAT: ChatSnapshot = { messages: [], pinned: null };

export type ChatCommand =
  | { t: "say"; text: string; reply?: string }
  | { t: "delete"; id: string }
  | { t: "think"; id: string }
  | { t: "pin"; id: string | null };

type Event = Record<string, unknown>;

type Entry = { seq: number; at: number; event: Event };

type State = { messages: Map<string, ChatMessage>; pinned: string | null };

const decoder = new TextDecoder();
const encoder = new TextEncoder();

export function encodeCommand(command: ChatCommand): Uint8Array {
  return encoder.encode(JSON.stringify(command));
}

function decodeRecord(record: LabRecord): Entry | null {
  try {
    const event: unknown = JSON.parse(decoder.decode(record.payload));
    return event && typeof event === "object" && !Array.isArray(event) ? { seq: record.seq, at: record.at, event: event as Event } : null;
  } catch {
    return null;
  }
}

export function chatAt(records: LabRecord[], count: number = records.length): ChatSnapshot {
  const entries = records
    .slice(0, count)
    .map(decodeRecord)
    .filter((entry): entry is Entry => entry !== null);
  return snapshot(fold(entries));
}

function fold(entries: Entry[]): State {
  const state: State = { messages: new Map(), pinned: null };
  entries.forEach((entry, index) => apply(state, entry, entries.slice(0, index)));
  return state;
}

function apply(state: State, { at, event }: Entry, before: Entry[]) {
  const id = text(event.id);
  switch (event.t) {
    case "say": {
      const by = text(event.by);
      const body = text(event.text).slice(0, MAX_MESSAGE_TEXT);
      if (id && by && body) {
        state.messages.set(id, { id, by, text: body, at, replyTo: text(event.reply) || null, thinkers: [] });
      }
      break;
    }
    case "delete":
      if (state.messages.delete(id) && state.pinned === id) {
        state.pinned = null;
      }
      break;
    case "think": {
      const message = state.messages.get(id);
      const by = text(event.by);
      if (message && by) {
        const others = message.thinkers.filter((person) => person !== by);
        state.messages.set(id, { ...message, thinkers: event.on === true ? [...others, by] : others });
      }
      break;
    }
    case "pin":
      state.pinned = id && state.messages.has(id) ? id : null;
      break;
    case "revert": {
      const to = typeof event.to === "number" ? event.to : -1;
      const earlier = fold(before.filter((entry) => entry.seq <= to));
      state.messages = earlier.messages;
      state.pinned = earlier.pinned;
      break;
    }
    case "seed": {
      state.messages = new Map();
      const items: unknown[] = Array.isArray(event.messages) ? event.messages : [];
      items.forEach((raw) => {
        if (!raw || typeof raw !== "object") {
          return;
        }
        const item = raw as Event;
        const itemId = text(item.id);
        const by = text(item.by);
        const body = text(item.text).slice(0, MAX_MESSAGE_TEXT);
        if (!itemId || !by || !body) {
          return;
        }
        const thinkers: unknown[] = Array.isArray(item.thinkers) ? item.thinkers : [];
        state.messages.set(itemId, {
          id: itemId,
          by,
          text: body,
          at: typeof item.at === "number" ? item.at : at,
          replyTo: text(item.reply) || null,
          thinkers: thinkers.filter((person): person is string => typeof person === "string"),
        });
      });
      const pinned = text(event.pinned);
      state.pinned = pinned && state.messages.has(pinned) ? pinned : null;
      break;
    }
  }
}

function snapshot(state: State): ChatSnapshot {
  const messages = [...state.messages.values()].sort((first, second) => first.at - second.at);
  return { messages, pinned: state.pinned };
}

function text(value: unknown): string {
  return typeof value === "string" ? value : "";
}
