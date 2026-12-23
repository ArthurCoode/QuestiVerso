import { afterEach, describe, expect, it, vi } from "vitest";
import { forgetLocalData } from "./local-data";

function fakeStorage(entries: Record<string, string>): Storage {
  const data = new Map(Object.entries(entries));
  return {
    get length() {
      return data.size;
    },
    key: (index) => [...data.keys()][index] ?? null,
    getItem: (key) => data.get(key) ?? null,
    setItem: (key, value) => void data.set(key, value),
    removeItem: (key) => void data.delete(key),
    clear: () => data.clear(),
  };
}

describe("forgetLocalData", () => {
  afterEach(() => {
    vi.unstubAllGlobals();
  });

  it("removes what the site kept on this device and nothing else", () => {
    const local = fakeStorage({ "questiverso:rascunho-quest:1": "{}", "questiverso:rascunho-quest:2": "{}", "outro-site": "fica" });
    const session = fakeStorage({ "questiverso:caminho": "[]" });
    vi.stubGlobal("window", { localStorage: local, sessionStorage: session });

    forgetLocalData();

    expect(local.length).toBe(1);
    expect(local.getItem("outro-site")).toBe("fica");
    expect(session.length).toBe(0);
  });
});
