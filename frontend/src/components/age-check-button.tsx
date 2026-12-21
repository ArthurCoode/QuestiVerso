"use client";

import { useState } from "react";
import { apiSend } from "@/lib/api-client";
import { ApiError } from "@/lib/api-error";
import button from "./button.module.css";
import { FormMessage } from "./field";

type Props = { returnTo: string; label?: string };

export function AgeCheckButton({ returnTo, label = "Confirmar minha idade" }: Props) {
  const [pending, setPending] = useState(false);
  const [message, setMessage] = useState("");

  async function start() {
    setPending(true);
    setMessage("");
    try {
      const { redirect } = await apiSend<{ redirect: string }>("POST", "/api/me/age-check", { returnTo });
      window.location.assign(redirect);
    } catch (error) {
      setMessage(error instanceof ApiError ? error.message : "Não foi possível começar a verificação agora.");
      setPending(false);
    }
  }

  return (
    <div>
      <button type="button" className={`${button.button} ${button.primary} ${button.wide}`} disabled={pending} onClick={start}>
        {pending ? "Abrindo a verificação..." : label}
      </button>
      <FormMessage>{message}</FormMessage>
    </div>
  );
}
