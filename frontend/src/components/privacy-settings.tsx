"use client";

import { useEffect, useId, useRef, useState } from "react";
import { apiSend } from "@/lib/api-client";
import { forgetLocalData } from "@/lib/local-data";
import { openFresh } from "@/lib/navigation";
import { useSubmit } from "@/lib/use-submit";
import button from "./button.module.css";
import { Field, FormMessage } from "./field";
import form from "./form.module.css";
import styles from "./privacy-settings.module.css";

export function DownloadData() {
  return (
    <div className={styles.block}>
      <p>Um arquivo JSON com tudo o que guardamos sobre você: conta, quests, respostas, seguidores, imagens, denúncias e notificações.</p>
      <a href="/api/me/export" download className={`${button.button} ${button.quiet}`}>
        Baixar meus dados
      </a>
    </div>
  );
}

export function DeleteAccount() {
  const id = useId();
  const dialogRef = useRef<HTMLDialogElement>(null);
  const [open, setOpen] = useState(false);
  const { formRef, onSubmit, onChange, pending, message, fields } = useSubmit(async (data) => {
    await apiSend("DELETE", "/api/me", { password: data.get("password") });
    forgetLocalData();
    openFresh("/?aviso=conta-excluida");
  });

  useEffect(() => {
    const dialog = dialogRef.current;
    if (open && dialog && !dialog.open) {
      dialog.showModal();
    } else if (!open && dialog?.open) {
      dialog.close();
    }
  }, [open]);

  return (
    <div className={styles.block}>
      <p>Apaga sua conta para sempre. Não dá para desfazer.</p>
      <button type="button" className={`${button.button} ${styles.danger}`} onClick={() => setOpen(true)}>
        Excluir minha conta
      </button>
      <dialog
        ref={dialogRef}
        className={styles.sheet}
        aria-labelledby={`${id}-titulo`}
        onCancel={(event) => {
          event.preventDefault();
          if (!pending) {
            setOpen(false);
          }
        }}
      >
        <h2 id={`${id}-titulo`}>Excluir sua conta?</h2>
        <ul className={styles.list}>
          <li>Seu nome, username, e-mail, data de nascimento e senha são apagados na hora.</li>
          <li>Sua foto e suas imagens são apagadas; suas quests e respostas saem do ar.</li>
          <li>Seguidores, quem você segue, bloqueios e &quot;me fez pensar&quot; somem.</li>
          <li>Não dá para recuperar. Se quiser uma cópia, baixe seus dados antes.</li>
        </ul>
        <form ref={formRef} className={form.form} onSubmit={onSubmit} onChange={onChange} noValidate>
          <Field label="Digite sua senha para confirmar" error={fields.password}>
            {(control) => <input {...control} name="password" type="password" autoComplete="current-password" required />}
          </Field>
          <FormMessage>{message}</FormMessage>
          <div className={styles.actions}>
            <button type="button" className={`${button.button} ${button.quiet}`} onClick={() => setOpen(false)} disabled={pending}>
              Cancelar
            </button>
            <button type="submit" className={`${button.button} ${styles.danger}`} disabled={pending}>
              {pending ? "Excluindo..." : "Excluir para sempre"}
            </button>
          </div>
        </form>
      </dialog>
    </div>
  );
}
