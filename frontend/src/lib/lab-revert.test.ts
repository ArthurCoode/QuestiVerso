import { describe, expect, it } from "vitest";
import * as Y from "yjs";
import { addCard, editCard, extendStroke, moveCard, removeCard, snapshot, startStroke } from "./lab-board";
import { revertUpdate } from "./lab-revert";

function recorder() {
  const doc = new Y.Doc();
  const payloads: Uint8Array[] = [];
  doc.on("update", (update: Uint8Array) => payloads.push(update));
  return { doc, payloads };
}

function rebuild(payloads: Uint8Array[]): Y.Doc {
  const doc = new Y.Doc();
  payloads.forEach((payload) => Y.applyUpdate(doc, payload));
  return doc;
}

describe("taking the board back", () => {
  it("leaves the board exactly as it was at the chosen point", () => {
    const { doc, payloads } = recorder();
    const kept = addCard(doc, "text", 100, 100, "ana", "o gelo boia");
    const stroke = startStroke(doc, "#fff", 4, "ana", 10, 10);
    extendStroke(doc, stroke, [20, 20]);
    const point = payloads.length;
    const before = snapshot(doc);

    editCard(doc, kept, "texto apagado por vandalismo");
    moveCard(doc, kept, 900, 700);
    addCard(doc, "formula", 300, 300, "bia", "x");
    removeCard(doc, kept);
    startStroke(doc, "#f00", 4, "bia", 50, 50);

    const revert = revertUpdate(payloads, point);
    expect(revert).not.toBeNull();
    Y.applyUpdate(doc, revert!);

    const after = snapshot(doc);
    expect(after.strokes).toEqual(before.strokes);
    expect(after.cards.map(({ text, x, y, kind }) => ({ text, x, y, kind }))).toEqual(
      before.cards.map(({ text, x, y, kind }) => ({ text, x, y, kind })),
    );
  });

  it("works on a copy that only knows the recorded changes", () => {
    const ana = recorder();
    addCard(ana.doc, "text", 100, 100, "ana", "primeira ideia");
    const point = ana.payloads.length;
    const bia = new Y.Doc();
    Y.applyUpdate(bia, Y.encodeStateAsUpdate(ana.doc));
    bia.on("update", (update: Uint8Array) => ana.payloads.push(update));
    addCard(bia, "text", 400, 400, "bia", "spam");

    const live = rebuild(ana.payloads);
    Y.applyUpdate(live, revertUpdate(ana.payloads, point)!);

    expect(snapshot(live).cards.map((card) => card.text)).toEqual(["primeira ideia"]);
  });

  it("can clear the whole board and has nothing to do at the end", () => {
    const { doc, payloads } = recorder();
    addCard(doc, "text", 100, 100, "ana", "algo");
    startStroke(doc, "#fff", 4, "ana", 10, 10);

    const live = rebuild(payloads);
    Y.applyUpdate(live, revertUpdate(payloads, 0)!);

    expect(snapshot(live)).toEqual({ cards: [], strokes: [] });
    expect(revertUpdate(payloads, payloads.length)).toBeNull();
  });
});
