import { describe, expect, it } from "vitest";
import * as Y from "yjs";
import { MAX_MESSAGE_TEXT, chatSnapshot, pinMessage, removeMessage, sendMessage, toggleThink } from "./lab-chat";

describe("lab chat", () => {
  it("keeps messages in order with who wrote them and what they answer", () => {
    const doc = new Y.Doc();
    const first = sendMessage(doc, "ana", "  Por que o gelo boia?  ", null, 10)!;
    sendMessage(doc, "bia", "A densidade cai ao congelar.", first, 20);

    expect(chatSnapshot(doc).messages).toEqual([
      { id: first, by: "ana", text: "Por que o gelo boia?", at: 10, replyTo: null, thinkers: [] },
      { id: expect.any(String), by: "bia", text: "A densidade cai ao congelar.", at: 20, replyTo: first, thinkers: [] },
    ]);
  });

  it("ignores empty messages and cuts long ones", () => {
    const doc = new Y.Doc();
    expect(sendMessage(doc, "ana", "   ")).toBeNull();
    sendMessage(doc, "ana", "x".repeat(MAX_MESSAGE_TEXT + 50));
    expect(chatSnapshot(doc).messages[0]?.text).toHaveLength(MAX_MESSAGE_TEXT);
  });

  it("counts each person's think once and lets them take it back", () => {
    const doc = new Y.Doc();
    const id = sendMessage(doc, "ana", "uma ideia")!;
    toggleThink(doc, id, "bia");
    toggleThink(doc, id, "caio");
    toggleThink(doc, id, "caio");
    expect(chatSnapshot(doc).messages[0]?.thinkers).toEqual(["bia"]);
  });

  it("pins a message and forgets the pin when the message goes away", () => {
    const doc = new Y.Doc();
    const id = sendMessage(doc, "ana", "a melhor explicação")!;
    toggleThink(doc, id, "bia");
    pinMessage(doc, id);
    expect(chatSnapshot(doc).pinned).toBe(id);

    removeMessage(doc, id);
    expect(chatSnapshot(doc)).toEqual({ messages: [], pinned: null, legacy: false });
    expect([...doc.getMap("thinks").keys()]).toEqual([]);
  });

  it("recognises a lab made on the old board", () => {
    const doc = new Y.Doc();
    doc.getMap("cards").set("card", new Y.Map());
    expect(chatSnapshot(doc).legacy).toBe(true);
  });
});
