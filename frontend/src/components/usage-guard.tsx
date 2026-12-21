"use client";

import { useEffect, useState } from "react";
import { apiSend } from "@/lib/api-client";
import type { Usage } from "@/lib/guardian";
import styles from "./guardian.module.css";

const BEAT = 60_000;

export function UsageGuard() {
  const [reason, setReason] = useState<string | null>(null);

  useEffect(() => {
    let stopped = false;

    async function beat() {
      if (document.visibilityState !== "visible") {
        return;
      }
      try {
        const usage = await apiSend<Usage>("POST", "/api/me/usage");
        if (!stopped) {
          setReason(usage.timeUp ? usage.reason : null);
        }
      } catch {
        return;
      }
    }

    beat();
    const timer = window.setInterval(beat, BEAT);
    document.addEventListener("visibilitychange", beat);
    return () => {
      stopped = true;
      window.clearInterval(timer);
      document.removeEventListener("visibilitychange", beat);
    };
  }, []);

  if (!reason) {
    return null;
  }

  return (
    <div className={styles.overlay} role="alertdialog" aria-modal="true" aria-labelledby="pausa-titulo" aria-describedby="pausa-texto">
      <div>
        <h2 id="pausa-titulo">Pausa</h2>
        <p id="pausa-texto">{reason}.</p>
        <p>Os limites foram combinados com o seu responsável.</p>
      </div>
    </div>
  );
}
