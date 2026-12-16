import * as Y from "yjs";

export const BOARD_WIDTH = 1600;
export const BOARD_HEIGHT = 1000;
export const CARD_WIDTH = 320;
export const MAX_CARD_TEXT = 1000;
export const LOCAL = Symbol("local");

export const INKS = ["#f3efe4", "#f2b24c", "#7fd1c7", "#f2917f", "#b9a6f2"] as const;

export type CardKind = "text" | "formula";

export type Card = { id: string; kind: CardKind; x: number; y: number; text: string; by: string };

export type Stroke = { id: string; color: string; width: number; points: number[]; by: string };

export type BoardSnapshot = { cards: Card[]; strokes: Stroke[] };

type Fields = Y.Map<unknown>;

export function cardsOf(doc: Y.Doc): Y.Map<Fields> {
  return doc.getMap<Fields>("cards");
}

export function strokesOf(doc: Y.Doc): Y.Map<Fields> {
  return doc.getMap<Fields>("strokes");
}

export function newId(): string {
  return typeof crypto !== "undefined" && "randomUUID" in crypto
    ? crypto.randomUUID()
    : Math.random().toString(36).slice(2) + Date.now().toString(36);
}

export function clampPoint(x: number, y: number): [number, number] {
  return [Math.round(Math.min(Math.max(x, 0), BOARD_WIDTH)), Math.round(Math.min(Math.max(y, 0), BOARD_HEIGHT))];
}

export function addCard(doc: Y.Doc, kind: CardKind, x: number, y: number, by: string, text = ""): string {
  const id = newId();
  const [left, top] = clampPoint(x, y);
  doc.transact(() => {
    const card = new Y.Map<unknown>();
    card.set("kind", kind);
    card.set("x", Math.min(left, BOARD_WIDTH - CARD_WIDTH));
    card.set("y", top);
    card.set("by", by);
    card.set("text", new Y.Text(text.slice(0, MAX_CARD_TEXT)));
    cardsOf(doc).set(id, card);
  }, LOCAL);
  return id;
}

export function moveCard(doc: Y.Doc, id: string, x: number, y: number): void {
  const card = cardsOf(doc).get(id);
  if (!card) {
    return;
  }
  const [left, top] = clampPoint(x, y);
  doc.transact(() => {
    card.set("x", Math.min(left, BOARD_WIDTH - CARD_WIDTH));
    card.set("y", top);
  }, LOCAL);
}

export function editCard(doc: Y.Doc, id: string, value: string): void {
  const text = cardsOf(doc).get(id)?.get("text");
  if (text instanceof Y.Text) {
    doc.transact(() => applyTextChange(text, value.slice(0, MAX_CARD_TEXT)), LOCAL);
  }
}

export function removeCard(doc: Y.Doc, id: string): void {
  doc.transact(() => cardsOf(doc).delete(id), LOCAL);
}

export function applyTextChange(text: Y.Text, next: string): void {
  const current = text.toString();
  if (current === next) {
    return;
  }
  let start = 0;
  while (start < current.length && start < next.length && current[start] === next[start]) {
    start++;
  }
  let endCurrent = current.length;
  let endNext = next.length;
  while (endCurrent > start && endNext > start && current[endCurrent - 1] === next[endNext - 1]) {
    endCurrent--;
    endNext--;
  }
  if (endCurrent > start) {
    text.delete(start, endCurrent - start);
  }
  if (endNext > start) {
    text.insert(start, next.slice(start, endNext));
  }
}

export function startStroke(doc: Y.Doc, color: string, width: number, by: string, x: number, y: number): string {
  const id = newId();
  doc.transact(() => {
    const stroke = new Y.Map<unknown>();
    stroke.set("color", color);
    stroke.set("width", width);
    stroke.set("by", by);
    const points = new Y.Array<number>();
    points.push(clampPoint(x, y));
    stroke.set("points", points);
    strokesOf(doc).set(id, stroke);
  }, LOCAL);
  return id;
}

export function extendStroke(doc: Y.Doc, id: string, points: number[]): void {
  const list = strokesOf(doc).get(id)?.get("points");
  if (list instanceof Y.Array && points.length > 0) {
    doc.transact(() => list.push(points), LOCAL);
  }
}

export function removeStroke(doc: Y.Doc, id: string): void {
  doc.transact(() => strokesOf(doc).delete(id), LOCAL);
}

export function snapshot(doc: Y.Doc): BoardSnapshot {
  const cards: Card[] = [];
  cardsOf(doc).forEach((card, id) => {
    const kind = card.get("kind");
    const text = card.get("text");
    cards.push({
      id,
      kind: kind === "formula" ? "formula" : "text",
      x: numberOr(card.get("x"), 0),
      y: numberOr(card.get("y"), 0),
      text: text instanceof Y.Text ? text.toString() : "",
      by: String(card.get("by") ?? ""),
    });
  });
  const strokes: Stroke[] = [];
  strokesOf(doc).forEach((stroke, id) => {
    const points = stroke.get("points");
    strokes.push({
      id,
      color: String(stroke.get("color") ?? INKS[0]),
      width: numberOr(stroke.get("width"), 4),
      points: points instanceof Y.Array ? points.toArray().filter((value): value is number => typeof value === "number") : [],
      by: String(stroke.get("by") ?? ""),
    });
  });
  return { cards, strokes };
}

export function strokeNear(strokes: Stroke[], x: number, y: number, radius: number): Stroke | undefined {
  return strokes.findLast((stroke) => {
    const reach = radius + stroke.width / 2;
    for (let p = 0; p + 1 < stroke.points.length; p += 2) {
      const dx = (stroke.points[p] ?? 0) - x;
      const dy = (stroke.points[p + 1] ?? 0) - y;
      if (dx * dx + dy * dy <= reach * reach) {
        return true;
      }
    }
    return false;
  });
}

export function pathOf(points: number[]): string {
  if (points.length < 2) {
    return "";
  }
  let path = `M${points[0]} ${points[1]}`;
  if (points.length === 2) {
    return `${path}l0.1 0`;
  }
  for (let p = 2; p + 1 < points.length; p += 2) {
    path += `L${points[p]} ${points[p + 1]}`;
  }
  return path;
}

function numberOr(value: unknown, fallback: number): number {
  return typeof value === "number" && Number.isFinite(value) ? value : fallback;
}
