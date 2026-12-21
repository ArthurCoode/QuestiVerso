import { describe, expect, it } from "vitest";
import { controlsProblem, describeEvent, minutesLabel, usageSummary } from "./guardian";

describe("guardian helpers", () => {
  it("validates the daily limit and the rest window", () => {
    expect(controlsProblem({ dailyMinutes: 10, restFrom: null, restUntil: null, approveFollowers: true })).toEqual({
      dailyMinutes: "Use de 15 minutos a 8 horas",
    });
    expect(controlsProblem({ dailyMinutes: null, restFrom: 22, restUntil: null, approveFollowers: true }).restFrom).toBe(
      "Escolha o início e o fim do descanso",
    );
    expect(controlsProblem({ dailyMinutes: null, restFrom: 7, restUntil: 7, approveFollowers: true }).restFrom).toContain("horas diferentes");
    expect(controlsProblem({ dailyMinutes: 90, restFrom: 22, restUntil: 7, approveFollowers: false })).toEqual({});
  });

  it("writes minutes the way people read them", () => {
    expect(minutesLabel(45)).toBe("45 min");
    expect(minutesLabel(120)).toBe("2 h");
    expect(minutesLabel(95)).toBe("1 h 35 min");
  });

  it("summarizes the day for the teenager", () => {
    expect(usageSummary({ tracked: false, usedMinutes: 0, dailyMinutes: null, restFrom: null, restUntil: null, reason: null, timeUp: false })).toBe("");
    expect(usageSummary({ tracked: true, usedMinutes: 30, dailyMinutes: 60, restFrom: 22, restUntil: 7, reason: null, timeUp: false })).toBe(
      "Hoje: 30 min de 1 h · descanso das 22h às 07h",
    );
  });

  it("names every consent event", () => {
    expect(describeEvent("linked")).toBe("Responsável autorizou a conta");
    expect(describeEvent("strange")).toBe("Registro");
  });
});
