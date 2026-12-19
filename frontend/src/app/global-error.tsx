"use client";

import { useEffect } from "react";
import { reportError } from "@/lib/report-error";

export default function GlobalError({ error }: { error: Error & { digest?: string } }) {
  useEffect(() => {
    reportError("render", error, error.digest);
  }, [error]);

  return (
    <html lang="pt-BR">
      <body style={{ margin: 0, minHeight: "100dvh", display: "grid", placeItems: "center", background: "#0e0f14", color: "#eceae3", fontFamily: "system-ui, sans-serif" }}>
        <main role="alert" style={{ maxWidth: "28rem", padding: "2rem", textAlign: "center" }}>
          <h1 style={{ fontSize: "1.4rem" }}>O QuestiVerso tropeçou</h1>
          <p style={{ color: "#9a9ca8", lineHeight: 1.5 }}>
            O problema é do nosso lado. Tente de novo em instantes.
            {error.digest ? ` Se continuar, informe o código ${error.digest}.` : ""}
          </p>
          <button
            type="button"
            onClick={() => window.location.reload()}
            style={{ marginTop: "1rem", minHeight: "2.75rem", padding: "0 1.4rem", border: 0, borderRadius: "999px", background: "#f2b544", color: "#0e0f14", font: "600 1rem system-ui, sans-serif", cursor: "pointer" }}
          >
            Tentar de novo
          </button>
        </main>
      </body>
    </html>
  );
}
