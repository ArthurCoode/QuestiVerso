"use client";

import { useState } from "react";
import { apiSend } from "@/lib/api-client";
import { ApiError } from "@/lib/api-error";
import button from "./button.module.css";
import { FormMessage } from "./field";
import form from "./form.module.css";

type Props = { code: string; childName: string | null };

export function GuardianConsent({ code, childName }: Props) {
  const [decided, setDecided] = useState<"yes" | "no" | null>(null);
  const [pending, setPending] = useState(false);
  const [message, setMessage] = useState("");

  async function decide(consent: boolean) {
    setPending(true);
    setMessage("");
    try {
      await apiSend("POST", "/api/auth/guardian", { token: code, consent });
      setDecided(consent ? "yes" : "no");
    } catch (error) {
      setMessage(error instanceof ApiError ? (error.fields.token ?? error.message) : "Não foi possível registrar agora.");
    } finally {
      setPending(false);
    }
  }

  if (!childName) {
    return (
      <div className={form.form}>
        <FormMessage>Este link expirou ou já foi usado. Peça para a pessoa criar a conta de novo.</FormMessage>
      </div>
    );
  }

  if (decided) {
    return (
      <div className={form.form}>
        <p className={form.notice} role="status">
          {decided === "yes"
            ? `Pronto. ${childName} já pode publicar. A conta continua privada: só quem ${childName} aceitar vê o que for publicado.`
            : `Autorização recusada. A conta de ${childName} continua sem publicar.`}
        </p>
      </div>
    );
  }

  return (
    <div className={form.form}>
      <ul className={form.footnote}>
        <li>A conta fica sempre privada: só quem {childName} aceitar vê as quests e as respostas.</li>
        <li>Não há mensagens privadas no QuestiVerso, e qualquer pessoa pode denunciar conteúdo à moderação.</li>
        <li>Você pode pedir a exclusão da conta a qualquer momento.</li>
      </ul>
      <FormMessage>{message}</FormMessage>
      <div>
        <button type="button" className={`${button.button} ${button.primary} ${button.wide}`} disabled={pending} onClick={() => decide(true)}>
          {pending ? "Registrando..." : `Autorizar ${childName}`}
        </button>
      </div>
      <div>
        <button type="button" className={`${button.button} ${button.quiet} ${button.wide}`} disabled={pending} onClick={() => decide(false)}>
          Recusar
        </button>
      </div>
    </div>
  );
}
