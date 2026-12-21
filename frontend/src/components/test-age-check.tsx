"use client";

import { useState } from "react";
import { apiSend } from "@/lib/api-client";
import { ApiError } from "@/lib/api-error";
import button from "./button.module.css";
import { FormMessage } from "./field";
import form from "./form.module.css";

type Props = { session: string; returnTo: string };

export function TestAgeCheck({ session, returnTo }: Props) {
  const [pending, setPending] = useState(false);
  const [message, setMessage] = useState("");

  async function answer(adult: boolean) {
    setPending(true);
    setMessage("");
    try {
      await apiSend("POST", `/api/me/age-check/${encodeURIComponent(session)}/test`, { adult });
      window.location.assign(returnTo);
    } catch (error) {
      setMessage(error instanceof ApiError ? error.message : "Não foi possível registrar agora.");
      setPending(false);
    }
  }

  return (
    <div className={form.form}>
      <p className={form.notice}>
        Este é o verificador de teste. Ele só existe fora de produção e serve para testar o fluxo sem um serviço de verificação de verdade.
      </p>
      <FormMessage>{message}</FormMessage>
      <button type="button" className={`${button.button} ${button.primary} ${button.wide}`} disabled={pending} onClick={() => answer(true)}>
        Simular pessoa adulta
      </button>
      <button type="button" className={`${button.button} ${button.quiet} ${button.wide}`} disabled={pending} onClick={() => answer(false)}>
        Simular menor de 18 anos
      </button>
    </div>
  );
}
