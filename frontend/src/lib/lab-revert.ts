import * as Y from "yjs";
import { cardsOf, strokesOf } from "./lab-board";

const LATER = Symbol("later");

export function revertUpdate(payloads: Uint8Array[], keep: number): Uint8Array | null {
  if (keep >= payloads.length) {
    return null;
  }
  const doc = new Y.Doc({ gc: false });
  payloads.slice(0, keep).forEach((payload) => Y.applyUpdate(doc, payload));
  const later = new Y.UndoManager([cardsOf(doc), strokesOf(doc)], {
    trackedOrigins: new Set([LATER]),
    captureTimeout: Number.MAX_SAFE_INTEGER,
  });
  payloads.slice(keep).forEach((payload) => Y.applyUpdate(doc, payload, LATER));
  const changes: Uint8Array[] = [];
  const collect = (update: Uint8Array) => changes.push(update);
  doc.on("update", collect);
  while (later.canUndo()) {
    later.undo();
  }
  doc.off("update", collect);
  later.destroy();
  doc.destroy();
  return changes.length > 0 ? Y.mergeUpdates(changes) : null;
}
