import { describe, expect, it } from "vitest";
import { ageOn, needsGuardian } from "./age";

const today = new Date(2026, 11, 20);

describe("ageOn", () => {
  it("counts birthdays that already happened this year", () => {
    expect(ageOn("2008-12-20", today)).toBe(18);
    expect(ageOn("2008-12-21", today)).toBe(17);
    expect(ageOn("2010-01-05", today)).toBe(16);
    expect(ageOn("", today)).toBeNull();
  });
});

describe("needsGuardian", () => {
  it("asks for a guardian only when minors are allowed", () => {
    expect(needsGuardian("2009-06-01", { minimumAge: 16, minorsEnabled: true, ageVerification: true, registrationOpen: true }, today)).toBe(true);
    expect(needsGuardian("2009-06-01", { minimumAge: 18, minorsEnabled: false, ageVerification: false, registrationOpen: true }, today)).toBe(false);
    expect(needsGuardian("1990-06-01", { minimumAge: 16, minorsEnabled: true, ageVerification: true, registrationOpen: true }, today)).toBe(false);
    expect(needsGuardian("2012-06-01", { minimumAge: 16, minorsEnabled: true, ageVerification: true, registrationOpen: true }, today)).toBe(false);
  });
});
