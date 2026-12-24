import { describe, expect, it } from "vitest";
import * as Y from "yjs";
import { chatSnapshot, pinMessage, removeMessage, sendMessage, toggleThink } from "./lab-chat";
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

describe("taking the conversation back", () => {
  it("leaves the conversation exactly as it was at the chosen point", () => {
    const { doc, payloads } = recorder();
    const kept = sendMessage(doc, "ana", "o gelo boia", null, 1)!;
    toggleThink(doc, kept, "bia");
    pinMessage(doc, kept);
    const point = payloads.length;
    const before = chatSnapshot(doc);

    sendMessage(doc, "bia", "spam spam", null, 2);
    toggleThink(doc, kept, "bia");
    removeMessage(doc, kept);

    const revert = revertUpdate(payloads, point);
    expect(revert).not.toBeNull();
    Y.applyUpdate(doc, revert!);

    expect(chatSnapshot(doc)).toEqual(before);
  });

  it("works on a copy that only knows the recorded changes", () => {
    const ana = recorder();
    sendMessage(ana.doc, "ana", "primeira ideia");
    const point = ana.payloads.length;
    const bia = new Y.Doc();
    Y.applyUpdate(bia, Y.encodeStateAsUpdate(ana.doc));
    bia.on("update", (update: Uint8Array) => ana.payloads.push(update));
    sendMessage(bia, "bia", "spam");

    const live = rebuild(ana.payloads);
    Y.applyUpdate(live, revertUpdate(ana.payloads, point)!);

    expect(chatSnapshot(live).messages.map((message) => message.text)).toEqual(["primeira ideia"]);
  });

  it("can clear the whole conversation and has nothing to do at the end", () => {
    const { doc, payloads } = recorder();
    sendMessage(doc, "ana", "algo");

    const live = rebuild(payloads);
    Y.applyUpdate(live, revertUpdate(payloads, 0)!);

    expect(chatSnapshot(live).messages).toEqual([]);
    expect(revertUpdate(payloads, payloads.length)).toBeNull();
  });
});
