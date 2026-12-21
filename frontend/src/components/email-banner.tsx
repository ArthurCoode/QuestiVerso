"use client";

import Link from "next/link";
import { usePathname } from "next/navigation";
import { useState } from "react";
import { apiSend } from "@/lib/api-client";
import { ApiError } from "@/lib/api-error";
import styles from "./email-banner.module.css";

const HIDDEN_ON = ["/confirmar-email", "/termos", "/privacidade"];

export function EmailBanner({ email }: { email: string }) {
  const pathname = usePathname();
  const [state, setState] = useState<{ sending: boolean; text: string }>({ sending: false, text: "" });

  if (HIDDEN_ON.includes(pathname)) {
    return null;
  }

  async function resend() {
    setState({ sending: true, text: "" });
    try {
      await apiSend("POST", "/api/me/email/verification");
      setState({ sending: false, text: `Enviamos um novo link para ${email}.` });
    } catch (error) {
      setState({ sending: false, text: error instanceof ApiError ? error.message : "Não foi possível enviar agora." });
    }
  }

  return (
    <aside className={styles.banner} aria-label="Confirme seu e-mail">
      <p>
        <strong>Confirme seu e-mail para publicar.</strong> Abra o link que enviamos para <span className={styles.email}>{email}</span>.
      </p>
      <button type="button" onClick={resend} disabled={state.sending}>
        {state.sending ? "Enviando..." : "Reenviar e-mail"}
      </button>
      <p role="status" className={styles.status}>
        {state.text}
      </p>
    </aside>
  );
}

export function GuardianBanner() {
  return (
    <aside className={styles.banner} aria-label="Falta a autorização do responsável">
      <p>
        <strong>Falta a autorização do seu responsável.</strong> Enviamos um e-mail para ele. Ele precisa entrar no QuestiVerso, confirmar a idade
        e autorizar. Até lá, você pode ler, mas ainda não pode publicar. <Link href="/configuracoes#responsavel">Ver o convite</Link>
      </p>
    </aside>
  );
}
