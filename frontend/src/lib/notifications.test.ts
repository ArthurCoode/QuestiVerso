import { describe, expect, it } from "vitest";
import { badgeLabel, describeNotification } from "./notifications";
import type { AppNotification } from "./types";

const base: AppNotification = {
  id: "1",
  type: "new_contribution",
  actor: { id: "a", username: "ana", displayName: "Ana" },
  count: 1,
  detail: null,
  targetType: "quest",
  questTitle: "Por que o céu é azul?",
  excerpt: null,
  link: "/quest/1",
  read: false,
  createdAt: "2026-12-19T12:00:00Z",
};

describe("describeNotification", () => {
  it("names who answered a quest", () => {
    expect(describeNotification(base)).toEqual({ actor: "Ana", text: "respondeu sua quest “Por que o céu é azul?”" });
  });

  it("groups repeated answers and reactions", () => {
    expect(describeNotification({ ...base, count: 2 }).text).toBe("e mais 1 pessoa responderam sua quest “Por que o céu é azul?”");
    expect(describeNotification({ ...base, type: "reaction", count: 4 }).text).toBe("e mais 3 pessoas disseram que sua resposta fez pensar");
  });

  it("explains moderation decisions without naming a moderator", () => {
    const hidden = describeNotification({ ...base, type: "moderation", actor: null, detail: "hide_content" });
    expect(hidden).toEqual({ actor: null, text: "A moderação ocultou o que você publicou em “Por que o céu é azul?”." });
    expect(describeNotification({ ...base, type: "moderation", actor: null, detail: "suspend_user", targetType: "user", questTitle: null }).text).toBe(
      "Sua conta foi suspensa pela moderação.",
    );
  });

  it("caps the badge", () => {
    expect(badgeLabel(3)).toBe("3");
    expect(badgeLabel(12)).toBe("9+");
  });
});

describe("lab notifications", () => {
  const lab: AppNotification = { ...base, targetType: "lab", link: "/lab/9", questTitle: "O tempo existe?" };

  it("tells followers about scheduled and live labs", () => {
    expect(describeNotification({ ...lab, type: "lab_scheduled" })).toEqual({ actor: "Ana", text: "agendou um laboratório sobre “O tempo existe?”" });
    expect(describeNotification({ ...lab, type: "lab_starting" }).text).toBe("abriu um laboratório ao vivo sobre “O tempo existe?”");
  });

  it("reminds the host without naming anyone", () => {
    expect(describeNotification({ ...lab, type: "lab_starting", actor: null, detail: "host" })).toEqual({
      actor: null,
      text: "Chegou a hora do seu laboratório sobre “O tempo existe?”. Abra a sala para começar.",
    });
  });

  it("tells teenagers and guardians what changed in the link", () => {
    expect(describeNotification({ ...base, type: "guardian", detail: "linked" })).toEqual({ actor: "Ana", text: "autorizou sua conta. Agora você pode publicar" });
    expect(describeNotification({ ...base, type: "guardian", actor: null, detail: "adult" }).actor).toBeNull();
    expect(describeNotification({ ...base, type: "guardian", detail: "for_guardian" }).text).toContain("painel do responsável");
  });
});
