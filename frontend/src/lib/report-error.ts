import { apiSend } from "./api-client";

type Source = "render" | "unhandled" | "rejection";

const LIMIT = 5;
let sent = 0;
const seen = new Set<string>();

export function reportError(source: Source, error: unknown, digest?: string): void {
  const message = (error instanceof Error ? error.message : String(error ?? "Erro desconhecido")).slice(0, 500) || "Erro sem mensagem";
  const key = `${source}:${message}:${digest ?? ""}`;
  if (sent >= LIMIT || seen.has(key) || typeof window === "undefined") {
    return;
  }
  seen.add(key);
  sent += 1;
  apiSend("POST", "/api/client-errors", { source, message, digest: digest?.slice(0, 100), path: window.location.pathname.slice(0, 300) }).catch(() => {});
}
