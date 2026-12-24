import { describe, expect, it } from "vitest";
import { formatDay, formatDayTitle, formatWeek, questIdFrom } from "./rituals";

describe("rituals", () => {
  it("names the day and the week in Portuguese", () => {
    expect(formatDay("2026-12-20")).toBe("domingo, 20 de dezembro");
    expect(formatDayTitle("2026-12-23")).toBe("Quarta-feira, 23 de dezembro");
    expect(formatWeek("2026-12-14")).toBe("14 de dez a 20 de dez");
  });

  it("finds the quest in a pasted link or id", () => {
    expect(questIdFrom("https://questiverso.com/quest/0193A2B4-1111-7abc-8def-0123456789ab?nivel=orbita")).toBe("0193a2b4-1111-7abc-8def-0123456789ab");
    expect(questIdFrom("qualquer coisa")).toBeNull();
  });
});
