import { describe, expect, it } from "vitest";
import { clientAddress } from "./client-address";

describe("clientAddress", () => {
  it("prefers the address the host platform sets", () => {
    expect(clientAddress(new Headers({ "x-real-ip": "203.0.113.5", "x-forwarded-for": "198.51.100.1, 10.0.0.1" }))).toBe("203.0.113.5");
  });

  it("falls back to the first forwarded address", () => {
    expect(clientAddress(new Headers({ "x-forwarded-for": " 2001:db8::1 , 10.0.0.1" }))).toBe("2001:db8::1");
  });

  it("ignores anything that is not an address", () => {
    expect(clientAddress(new Headers({ "x-real-ip": "<script>", "x-forwarded-for": "unknown" }))).toBeNull();
    expect(clientAddress(new Headers())).toBeNull();
  });
});
