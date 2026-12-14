import { describe, expect, it } from "vitest";
import { loginPath, oneOf, safeReturnPath } from "./params";

describe("safeReturnPath", () => {
  it.each(["/", "/nova", "/quest/123?nivel=abyss#respostas"])("keeps the internal path %s", (path) => {
    expect(safeReturnPath(path)).toBe(path);
  });

  it.each(["https://evil.example", "//evil.example", "/\\evil.example", "/\t/evil.example", "javascript:alert(1)", "", undefined, null, ["/a"]])(
    "rejects %s",
    (path) => {
      expect(safeReturnPath(path)).toBe("/");
    },
  );

  it("survives the round trip through the login address", () => {
    const address = new URL(loginPath("/quest/1?nivel=orbit"), "http://localhost");
    expect(safeReturnPath(address.searchParams.get("voltar"))).toBe("/quest/1?nivel=orbit");
  });
});

describe("oneOf", () => {
  it("accepts only listed values", () => {
    expect(oneOf(["a", "b"], "b")).toBe("b");
    expect(oneOf(["a", "b"], "c")).toBeUndefined();
    expect(oneOf(["a", "b"], ["a"])).toBeUndefined();
  });
});
