import { describe, expect, it } from "vitest";
import { calendarFile } from "./calendar";

describe("calendarFile", () => {
  it("builds a one hour event people can add to their calendar", () => {
    const file = calendarFile({ id: "9", title: "Tempo, existe; ou não?", start: "2026-12-21T22:30:00.000Z", url: "https://questiverso.com/lab/9" });
    expect(file).toContain("DTSTART:20261221T223000Z\r\nDTEND:20261221T233000Z");
    expect(file).toContain("SUMMARY:Laboratório: Tempo\\, existe\\; ou não?");
    expect(file).toContain("UID:9@questiverso");
  });
});
