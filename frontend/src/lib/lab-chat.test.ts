import { describe, expect, it } from "vitest";
import { chatAt, encodeCommand } from "./lab-chat";
import type { LabRecord } from "./lab-protocol";

const encoder = new TextEncoder();

function events(...items: Record<string, unknown>[]): LabRecord[] {
  return items.map((event, index) => ({ seq: index + 1, at: (index + 1) * 10, payload: encoder.encode(JSON.stringify(event)) }));
}

describe("lab chat", () => {
  it("keeps messages in order with who wrote them and what they answer", () => {
    const records = events(
      { t: "say", id: "m1", by: "ana", text: "Por que o gelo boia?" },
      { t: "say", id: "m2", by: "bia", text: "A densidade cai ao congelar.", reply: "m1" },
    );
    expect(chatAt(records).messages).toEqual([
      { id: "m1", by: "ana", text: "Por que o gelo boia?", at: 10, replyTo: null, thinkers: [] },
      { id: "m2", by: "bia", text: "A densidade cai ao congelar.", at: 20, replyTo: "m1", thinkers: [] },
    ]);
    expect(chatAt(records, 1).messages).toHaveLength(1);
  });

  it("counts each person's think once and lets them take it back", () => {
    const records = events(
      { t: "say", id: "m1", by: "ana", text: "uma ideia" },
      { t: "think", id: "m1", by: "bia", on: true },
      { t: "think", id: "m1", by: "caio", on: true },
      { t: "think", id: "m1", by: "caio", on: false },
    );
    expect(chatAt(records).messages[0]?.thinkers).toEqual(["bia"]);
  });

  it("pins a message and forgets the pin when the message is deleted", () => {
    const records = events({ t: "say", id: "m1", by: "ana", text: "a melhor explicação" }, { t: "pin", id: "m1", by: "ana" });
    expect(chatAt(records).pinned).toBe("m1");
    expect(chatAt([...records, ...events({}, {}, { t: "delete", id: "m1", by: "ana" }).slice(2)])).toEqual({ messages: [], pinned: null });
  });

  it("goes back to an earlier point and starts from a seed", () => {
    const records = events(
      { t: "say", id: "m1", by: "ana", text: "bom" },
      { t: "say", id: "m2", by: "bia", text: "vandalismo" },
      { t: "revert", to: 1, by: "ana" },
      { t: "say", id: "m3", by: "ana", text: "depois" },
    );
    expect(chatAt(records).messages.map((message) => message.text)).toEqual(["bom", "depois"]);

    const seeded = events({ t: "seed", messages: [{ id: "m1", by: "ana", text: "trazida", at: 5, thinkers: ["bia"] }], pinned: "m1" });
    expect(chatAt(seeded)).toEqual({
      messages: [{ id: "m1", by: "ana", text: "trazida", at: 5, replyTo: null, thinkers: ["bia"] }],
      pinned: "m1",
    });
  });

  it("ignores what is not a chat event and sends commands as JSON", () => {
    const broken: LabRecord[] = [{ seq: 1, at: 0, payload: new Uint8Array([1, 2, 3]) }];
    expect(chatAt(broken)).toEqual({ messages: [], pinned: null });
    expect(new TextDecoder().decode(encodeCommand({ t: "say", text: "oi" }))).toBe('{"t":"say","text":"oi"}');
  });
});
