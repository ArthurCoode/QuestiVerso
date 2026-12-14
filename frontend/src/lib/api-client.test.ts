import { beforeEach, describe, expect, it, vi } from "vitest";
import { apiSend, forgetCsrf } from "./api-client";

const json = (status: number, body: unknown) => new Response(JSON.stringify(body), { status });
const token = (value: string) => json(200, { headerName: "X-CSRF-TOKEN", token: value });
const csrfFailure = () => json(403, { detail: "Token CSRF ausente ou inválido" });

const fetchMock = vi.fn<typeof fetch>();
const sentToken = (call: number) => new Headers(fetchMock.mock.calls[call]?.[1]?.headers).get("X-CSRF-TOKEN");

beforeEach(() => {
  forgetCsrf();
  fetchMock.mockReset();
  vi.stubGlobal("fetch", fetchMock);
});

describe("apiSend", () => {
  it("fetches the token once and reuses it", async () => {
    fetchMock.mockResolvedValueOnce(token("a")).mockResolvedValueOnce(json(200, 1)).mockResolvedValueOnce(json(200, 2));

    await apiSend("POST", "/api/x", {});
    expect(await apiSend("POST", "/api/x", {})).toBe(2);

    expect(fetchMock).toHaveBeenCalledTimes(3);
    expect(sentToken(2)).toBe("a");
  });

  it("renews an expired token and repeats the request", async () => {
    fetchMock
      .mockResolvedValueOnce(token("old"))
      .mockResolvedValueOnce(csrfFailure())
      .mockResolvedValueOnce(token("new"))
      .mockResolvedValueOnce(json(200, "ok"));

    expect(await apiSend("PUT", "/api/x")).toBe("ok");
    expect(sentToken(3)).toBe("new");
  });

  it("gives up after one retry", async () => {
    fetchMock.mockImplementation(async (url) => (String(url).endsWith("/csrf") ? token("a") : csrfFailure()));

    await expect(apiSend("POST", "/api/x")).rejects.toMatchObject({ status: 403 });
    expect(fetchMock).toHaveBeenCalledTimes(4);
  });

  it("does not repeat a request refused for another reason", async () => {
    fetchMock.mockResolvedValueOnce(token("a")).mockResolvedValueOnce(json(403, { detail: "Você não tem permissão para isso" }));

    await expect(apiSend("POST", "/api/x")).rejects.toMatchObject({ message: "Você não tem permissão para isso" });
    expect(fetchMock).toHaveBeenCalledTimes(2);
  });

  it("exposes the field errors", async () => {
    fetchMock
      .mockResolvedValueOnce(token("a"))
      .mockResolvedValueOnce(json(400, { detail: "Confira os campos informados", errors: { title: "Muito curto" } }));

    await expect(apiSend("POST", "/api/x")).rejects.toMatchObject({ fields: { title: "Muito curto" } });
  });

  it("explains a connection failure and recovers on the next attempt", async () => {
    fetchMock.mockRejectedValueOnce(new TypeError("fetch failed"));
    await expect(apiSend("POST", "/api/x")).rejects.toMatchObject({ status: 0 });

    fetchMock.mockResolvedValueOnce(token("a")).mockResolvedValueOnce(json(200, "ok"));
    expect(await apiSend("POST", "/api/x")).toBe("ok");
  });
});
