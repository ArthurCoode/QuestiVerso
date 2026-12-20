import { ApiError, toApiError } from "./api-error";

type Csrf = { headerName: string; token: string };

let csrf: Promise<Csrf> | null = null;

export async function apiGet<T>(path: string): Promise<T> {
  return readJson<T>(await request(path));
}

export async function apiSend<T>(method: "POST" | "PUT" | "DELETE", path: string, body?: unknown): Promise<T> {
  const response = await sendWithCsrf(method, path, body);
  return readJson<T>(response);
}

export async function apiUpload<T>(path: string, form: FormData): Promise<T> {
  return readJson<T>(await sendWithCsrf("POST", path, form));
}

export async function csrfHeaders(): Promise<Record<string, string>> {
  csrf ??= apiGet<Csrf>("/api/auth/csrf");
  try {
    const token = await csrf;
    return { [token.headerName]: token.token };
  } catch (error) {
    forgetCsrf();
    throw error;
  }
}

export function forgetCsrf(): void {
  csrf = null;
}

async function sendWithCsrf(method: string, path: string, body: unknown, isRetry = false): Promise<Response> {
  csrf ??= apiGet<Csrf>("/api/auth/csrf");
  let token: Csrf;
  try {
    token = await csrf;
  } catch (error) {
    forgetCsrf();
    throw error;
  }
  const form = body instanceof FormData;
  const response = await request(path, {
    method,
    headers: { [token.headerName]: token.token, ...(body === undefined || form ? {} : { "Content-Type": "application/json" }) },
    body: body === undefined ? undefined : form ? body : JSON.stringify(body),
  });
  if (response.status === 403 && !isRetry && (await isCsrfFailure(response))) {
    forgetCsrf();
    return sendWithCsrf(method, path, body, true);
  }
  return response;
}

async function isCsrfFailure(response: Response): Promise<boolean> {
  const problem = await response.clone().json().catch(() => null);
  return typeof problem?.detail === "string" && problem.detail.includes("CSRF");
}

async function request(path: string, init?: RequestInit): Promise<Response> {
  let response: Response;
  try {
    response = await fetch(path, { cache: "no-store", ...init });
  } catch {
    throw new ApiError(0, "Não conseguimos falar com o servidor. Confira sua conexão e tente de novo.");
  }
  return response;
}

async function readJson<T>(response: Response): Promise<T> {
  if (!response.ok) {
    throw await toApiError(response);
  }
  return (response.status === 204 ? undefined : await response.json()) as T;
}
