"use client";

import Link from "next/link";
import { apiSend } from "@/lib/api-client";
import { openFresh } from "@/lib/navigation";
import { useSubmit } from "@/lib/use-submit";
import button from "./button.module.css";
import { Field, FormMessage } from "./field";
import form from "./form.module.css";

export function LoginForm({ returnTo, notice }: { returnTo: string; notice?: string }) {
  const { formRef, onSubmit, onChange, pending, message, fields } = useSubmit(async (data) => {
    await apiSend("POST", "/api/auth/login", { email: data.get("email"), password: data.get("password") });
    openFresh(returnTo);
  });

  return (
    <form ref={formRef} className={form.form} onSubmit={onSubmit} onChange={onChange} method="post" noValidate>
      {notice && (
        <p className={form.notice} role="status">
          {notice}
        </p>
      )}
      <Field label="E-mail" error={fields.email}>
        {(control) => <input {...control} name="email" type="email" autoComplete="email" />}
      </Field>
      <Field label="Senha" error={fields.password}>
        {(control) => <input {...control} name="password" type="password" autoComplete="current-password" />}
      </Field>
      <Link href="/esqueci-a-senha" className={form.forgot}>
        Esqueci minha senha
      </Link>
      <FormMessage>{message}</FormMessage>
      <div>
        <button type="submit" className={`${button.button} ${button.primary} ${button.wide}`} disabled={pending}>
          {pending ? "Entrando..." : "Entrar"}
        </button>
      </div>
      <p className={form.footnote}>
        Ainda não tem conta? <Link href={`/cadastro?voltar=${encodeURIComponent(returnTo)}`}>Crie a sua</Link>.
      </p>
    </form>
  );
}
