import * as Y from "yjs";

export const MAX_MESSAGE_TEXT = 1000;
export const LOCAL = Symbol("local");

export type ChatMessage = {
  id: string;
  by: string;
  text: string;
  at: number;
  replyTo: string | null;
  thinkers: string[];
};

export type ChatSnapshot = { messages: ChatMessage[]; pinned: string | null; legacy: boolean };

export const EMPTY_CHAT: ChatSnapshot = { messages: [], pinned: null, legacy: false };

type Fields = Y.Map<unknown>;

export function messagesOf(doc: Y.Doc): Y.Array<Fields> {
  return doc.getArray<Fields>("messages");
}

export function thinksOf(doc: Y.Doc): Y.Map<boolean> {
  return doc.getMap<boolean>("thinks");
}

export function metaOf(doc: Y.Doc): Y.Map<unknown> {
  return doc.getMap<unknown>("meta");
}

export function chatTypes(doc: Y.Doc): Y.AbstractType<unknown>[] {
  return [messagesOf(doc), thinksOf(doc), metaOf(doc), doc.getMap("cards"), doc.getMap("strokes")] as Y.AbstractType<unknown>[];
}

export function newId(): string {
  return typeof crypto !== "undefined" && "randomUUID" in crypto
    ? crypto.randomUUID()
    : Math.random().toString(36).slice(2) + Date.now().toString(36);
}

export function sendMessage(doc: Y.Doc, by: string, text: string, replyTo: string | null = null, at = Date.now()): string | null {
  const body = text.trim().slice(0, MAX_MESSAGE_TEXT);
  if (!body) {
    return null;
  }
  const id = newId();
  doc.transact(() => {
    const message = new Y.Map<unknown>();
    message.set("id", id);
    message.set("by", by);
    message.set("text", body);
    message.set("at", at);
    if (replyTo) {
      message.set("reply", replyTo);
    }
    messagesOf(doc).push([message]);
  }, LOCAL);
  return id;
}

export function removeMessage(doc: Y.Doc, id: string): void {
  const list = messagesOf(doc);
  const index = list.toArray().findIndex((message) => message.get("id") === id);
  if (index < 0) {
    return;
  }
  doc.transact(() => {
    list.delete(index, 1);
    const thinks = thinksOf(doc);
    [...thinks.keys()].filter((key) => key.startsWith(`${id}|`)).forEach((key) => thinks.delete(key));
    if (metaOf(doc).get("pinned") === id) {
      metaOf(doc).delete("pinned");
    }
  }, LOCAL);
}

export function toggleThink(doc: Y.Doc, id: string, userId: string): void {
  const key = `${id}|${userId}`;
  const thinks = thinksOf(doc);
  doc.transact(() => {
    if (thinks.has(key)) {
      thinks.delete(key);
    } else {
      thinks.set(key, true);
    }
  }, LOCAL);
}

export function pinMessage(doc: Y.Doc, id: string | null): void {
  doc.transact(() => {
    if (id) {
      metaOf(doc).set("pinned", id);
    } else {
      metaOf(doc).delete("pinned");
    }
  }, LOCAL);
}

export function chatSnapshot(doc: Y.Doc): ChatSnapshot {
  const thinkers = new Map<string, string[]>();
  thinksOf(doc).forEach((value, key) => {
    const split = key.indexOf("|");
    if (!value || split < 0) {
      return;
    }
    const id = key.slice(0, split);
    thinkers.set(id, [...(thinkers.get(id) ?? []), key.slice(split + 1)]);
  });
  const messages: ChatMessage[] = [];
  messagesOf(doc).forEach((message) => {
    const id = message.get("id");
    const text = message.get("text");
    if (typeof id !== "string" || typeof text !== "string" || !text) {
      return;
    }
    const reply = message.get("reply");
    const at = message.get("at");
    messages.push({
      id,
      by: String(message.get("by") ?? ""),
      text: text.slice(0, MAX_MESSAGE_TEXT),
      at: typeof at === "number" && Number.isFinite(at) ? at : 0,
      replyTo: typeof reply === "string" ? reply : null,
      thinkers: thinkers.get(id) ?? [],
    });
  });
  messages.sort((first, second) => first.at - second.at);
  const pinned = metaOf(doc).get("pinned");
  const legacy = messages.length === 0 && (doc.getMap("cards").size > 0 || doc.getMap("strokes").size > 0);
  return { messages, pinned: typeof pinned === "string" && messages.some((message) => message.id === pinned) ? pinned : null, legacy };
}
