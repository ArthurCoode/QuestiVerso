"use client";

import { useState } from "react";
import { apiSend } from "@/lib/api-client";
import { forgetLocalData } from "@/lib/local-data";
import { openFresh } from "@/lib/navigation";
import button from "./button.module.css";

export function LogoutButton() {
  const [state, setState] = useState<"idle" | "leaving" | "failed">("idle");

  async function logOut() {
    setState("leaving");
    try {
      await apiSend("POST", "/api/auth/logout");
      forgetLocalData();
      openFresh("/");
    } catch {
      setState("failed");
    }
  }

  return (
    <button type="button" className={`${button.button} ${button.quiet} ${button.wide}`} onClick={logOut} disabled={state === "leaving"}>
      {state === "failed" ? "Não saiu. Tentar de novo" : "Sair"}
    </button>
  );
}
