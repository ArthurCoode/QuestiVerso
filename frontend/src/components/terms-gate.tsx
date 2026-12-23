"use client";

import Link from "next/link";
import { usePathname, useRouter } from "next/navigation";
import { useEffect, useId, useRef, useState } from "react";
import { apiSend } from "@/lib/api-client";
import { ApiError } from "@/lib/api-error";
import { TERMS_DATE, TERMS_VERSION } from "@/lib/legal";
import { forgetLocalData } from "@/lib/local-data";
import { openFresh } from "@/lib/navigation";
import button from "./button.module.css";
import styles from "./terms-gate.module.css";

const FREE_PATHS = ["/termos", "/privacidade", "/configuracoes"];

export function TermsGate() {
  const id = useId();
  const pathname = usePathname();
  const router = useRouter();
  const dialogRef = useRef<HTMLDialogElement>(null);
  const [state, setState] = useState<{ pending: boolean; error: string; done: boolean }>({ pending: false, error: "", done: false });
  const shown = !state.done && !FREE_PATHS.includes(pathname);

  useEffect(() => {
    const dialog = dialogRef.current;
    if (shown && dialog && !dialog.open) {
      dialog.showModal();
    } else if (!shown && dialog?.open) {
      dialog.close();
    }
  }, [shown]);

  async function accept() {
    setState({ pending: true, error: "", done: false });
    try {
      await apiSend("PUT", "/api/me/terms", { version: TERMS_VERSION });
      setState({ pending: false, error: "", done: true });
      router.refresh();
    } catch (error) {
      setState({ pending: false, error: error instanceof ApiError ? error.message : "Não foi possível agora. Tente de novo.", done: false });
    }
  }

  async function leave() {
    await apiSend("POST", "/api/auth/logout").catch(() => {});
    forgetLocalData();
    openFresh("/");
  }

  return (
    <dialog
      ref={dialogRef}
      className={styles.gate}
      aria-labelledby={`${id}-titulo`}
      aria-describedby={`${id}-texto`}
      onCancel={(event) => event.preventDefault()}
    >
      <h2 id={`${id}-titulo`}>Atualizamos nossos termos</h2>
      <p id={`${id}-texto`}>
        Para continuar no QuestiVerso, leia e aceite os <Link href="/termos">Termos de Uso</Link> e a{" "}
        <Link href="/privacidade">Política de Privacidade</Link>, versão de {TERMS_DATE}. Eles explicam as regras da comunidade, quais dados
        guardamos e como você baixa ou apaga tudo.
      </p>
      <p role="alert" className={styles.error}>
        {state.error}
      </p>
      <div className={styles.actions}>
        <button type="button" className={`${button.button} ${button.primary} ${button.wide}`} onClick={accept} disabled={state.pending}>
          {state.pending ? "Salvando..." : "Li e aceito"}
        </button>
        <button type="button" className={`${button.button} ${button.quiet} ${button.wide}`} onClick={leave} disabled={state.pending}>
          Agora não, sair da conta
        </button>
      </div>
      <p className={styles.small}>
        Não concorda? Você pode <Link href="/configuracoes#seus-dados">baixar seus dados ou excluir a conta</Link>.
      </p>
    </dialog>
  );
}
