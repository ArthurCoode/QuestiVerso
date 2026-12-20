import { describe, expect, it } from "vitest";
import { formatWhen, fromLocalInput, toLocalInput, untilText } from "./schedule";

describe("schedule", () => {
  it("reads the picker in Brasília time", () => {
    expect(fromLocalInput("2026-12-21T19:30")).toBe("2026-12-21T22:30:00.000Z");
    expect(fromLocalInput("21/12/2026")).toBeNull();
    expect(toLocalInput(new Date("2026-12-21T22:30:00Z"))).toBe("2026-12-21T19:30");
  });

  it("writes the date people will read", () => {
    expect(formatWhen("2026-12-21T22:30:00Z")).toBe("seg, 21 de dez às 19:30");
  });

  it("counts down to the start", () => {
    const now = new Date("2026-12-20T12:00:00Z").getTime();
    expect(untilText("2026-12-20T12:00:30Z", now)).toBe("Começa em 1 min");
    expect(untilText("2026-12-20T14:05:00Z", now)).toBe("Começa em 2 h 5 min");
    expect(untilText("2026-12-20T15:00:00Z", now)).toBe("Começa em 3 h");
    expect(untilText("2026-12-21T13:00:00Z", now)).toBe("Começa amanhã");
    expect(untilText("2026-12-25T12:00:00Z", now)).toBe("Começa em 5 dias");
    expect(untilText("2026-12-20T11:00:00Z", now)).toBe("Na hora marcada");
  });
});
