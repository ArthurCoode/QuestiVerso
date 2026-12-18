import { describe, expect, it } from "vitest";
import { excerpt, plainText } from "./plain-text";

describe("plainText", () => {
  it("drops markdown, html and display formulas but keeps inline math", () => {
    expect(plainText("O zero é um *nome* para a **ausência**.\n\n<b>sem html</b> e $E = mc^2$ $$\\int x$$ [fonte](https://a.b)")).toBe(
      "O zero é um nome para a ausência. sem html e E = mc^2 fonte",
    );
  });
});

describe("excerpt", () => {
  it("keeps short texts whole", () => {
    expect(excerpt("Uma resposta curta.")).toBe("Uma resposta curta.");
  });

  it("cuts long texts at a word with an ellipsis", () => {
    const text = "palavra ".repeat(40);
    const cut = excerpt(text, 50);
    expect(cut.length).toBeLessThanOrEqual(50);
    expect(cut.endsWith("palavra…")).toBe(true);
  });
});
