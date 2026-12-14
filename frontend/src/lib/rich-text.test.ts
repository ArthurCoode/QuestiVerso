import { describe, expect, it } from "vitest";
import { parseRichText } from "./rich-text";

const text = (value: string) => ({ kind: "text", value });
const formula = (value: string) => ({ kind: "formula", value });
const paragraph = (...content: object[]) => ({ kind: "paragraph", content });

describe("parseRichText", () => {
  it("splits paragraphs on blank lines and keeps single line breaks", () => {
    expect(parseRichText("um\ndois\n\n  \ntrês\r\n\r\nquatro")).toEqual([
      paragraph(text("um\ndois")),
      paragraph(text("três")),
      paragraph(text("quatro")),
    ]);
  });

  it("finds formulas inside a paragraph", () => {
    expect(parseRichText("Pela equação $E = mc^2$, e $x$.")).toEqual([
      paragraph(text("Pela equação "), formula("E = mc^2"), text(", e "), formula("x"), text(".")),
    ]);
  });

  it("separates display formulas from the surrounding text", () => {
    expect(parseRichText("antes\n$$\na + b\n$$\ndepois")).toEqual([
      paragraph(text("antes")),
      formula("a + b"),
      paragraph(text("depois")),
    ]);
  });

  it.each(["Custa $10 e depois $20", "R$ 10 ou R$ 20", "um $ solto", "$$", ""])("does not mistake money for a formula: %s", (value) => {
    const formulas = parseRichText(value).flatMap((block) =>
      block.kind === "formula" ? [block] : block.content.filter((part) => part.kind === "formula"),
    );
    expect(formulas).toEqual([]);
  });

  it("handles a long run of unmatched symbols quickly", () => {
    const start = performance.now();
    parseRichText("$a ".repeat(6600));
    parseRichText("$" + "a".repeat(19999));
    expect(performance.now() - start).toBeLessThan(500);
  });
});
