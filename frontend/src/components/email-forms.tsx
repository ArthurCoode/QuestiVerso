"use client";

import Link from "next/link";
import { useState } from "react";
import { apiSend, forgetCsrf } from "@/lib/api-client";
import { openFresh } from "@/lib/navigation";
import { useSubmit } from "@/lib/use-submit";
import button from "./button.module.css";
import { Field, FormMessage } from "./field";
import form from "./form.module.css";

export function ConfirmEmail({ code }: { code: string }) {
  const [confirmed, setConfirmed] = useState(false);
  const { formRef, onSubmit, pending, message, fields } = useSubmit(async () => {
    await apiSend("POST", "/api/auth/email/verify", { token: code });
    setConfirmed(true);
  });

  if (confirmed) {
    return (
      <div className={form.form}>
        <p className={form.notice} role="status">
          E-mail confirmado. Agora você pode publicar quests, responder e abrir laboratórios.
        </p>
        <div>
          <button type="button" className={`${button.button} ${button.primary} ${button.wide}`} onClick={() => openFresh("/")}>
            Ir para o início
          </button>
        </div>
      </div>
    );
  }

  return (
    <form ref={formRef} className={form.form} onSubmit={onSubmit} method="post" noValidate>
      <FormMessage>{fields.token ?? message}</FormMessage>
      <div>
        <button type="submit" className={`${button.button} ${button.primary} ${button.wide}`} disabled={pending || !code}>
          {pending ? "Confirmando..." : "Confirmar meu e-mail"}
        </button>
      </div>
      {(fields.token || !code) && (
        <p className={form.footnote}>
          Entre na sua conta e peça um novo link em <Link href="/configuracoes">Configurações</Link>.
        </p>
      )}
    </form>
  );
}

export function ForgotPasswordForm() {
  const [sentTo, setSentTo] = useState<string | null>(null);
  const { formRef, onSubmit, onChange, pending, message, fields } = useSubmit(async (data) => {
    const email = String(data.get("email") ?? "");
    await apiSend("POST", "/api/auth/password/forgot", { email });
    setSentTo(email);
  });

  return (
    <form ref={formRef} className={form.form} onSubmit={onSubmit} onChange={onChange} method="post" noValidate>
      <Field label="E-mail da conta" error={fields.email}>
        {(control) => <input {...control} name="email" type="email" autoComplete="email" />}
      </Field>
      <p className={form.notice} role="status">
        {sentTo && `Se existir uma conta com ${sentTo}, enviamos um link para criar uma nova senha. Ele vale por 1 hora. Confira também a caixa de spam.`}
      </p>
      <FormMessage>{message}</FormMessage>
      <div>
        <button type="submit" className={`${button.button} ${button.primary} ${button.wide}`} disabled={pending}>
          {pending ? "Enviando..." : sentTo ? "Enviar de novo" : "Enviar link"}
        </button>
      </div>
      <p className={form.footnote}>
        Lembrou? <Link href="/entrar">Entrar</Link>.
      </p>
    </form>
  );
}

export function NewPasswordForm({ code }: { code: string }) {
  const { formRef, onSubmit, onChange, pending, message, fields } = useSubmit(async (data) => {
    await apiSend("POST", "/api/auth/password/reset", { token: code, newPassword: data.get("newPassword") });
    forgetCsrf();
    openFresh("/entrar?aviso=senha-trocada");
  });

  return (
    <form ref={formRef} className={form.form} onSubmit={onSubmit} onChange={onChange} method="post" noValidate>
      <Field label="Sua nova senha" hint="Pelo menos 10 caracteres. Uma frase fácil de lembrar funciona bem." error={fields.newPassword}>
        {(control) => <input {...control} name="newPassword" type="password" autoComplete="new-password" minLength={10} />}
      </Field>
      <FormMessage>{fields.token ?? message}</FormMessage>
      <div>
        <button type="submit" className={`${button.button} ${button.primary} ${button.wide}`} disabled={pending || !code}>
          {pending ? "Salvando..." : "Salvar nova senha"}
        </button>
      </div>
      {(fields.token || !code) && (
        <p className={form.footnote}>
          <Link href="/esqueci-a-senha">Peça um novo link</Link>.
        </p>
      )}
    </form>
  );
}
