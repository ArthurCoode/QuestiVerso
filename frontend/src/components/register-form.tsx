"use client";

import Link from "next/link";
import { apiSend } from "@/lib/api-client";
import { openFresh } from "@/lib/navigation";
import { loginPath } from "@/lib/params";
import { useSubmit } from "@/lib/use-submit";
import button from "./button.module.css";
import { Field, FormMessage } from "./field";
import form from "./form.module.css";

export function RegisterForm({ returnTo }: { returnTo: string }) {
  const { formRef, onSubmit, onChange, pending, message, fields } = useSubmit(async (data) => {
    const email = data.get("email");
    const password = data.get("password");
    await apiSend("POST", "/api/auth/register", {
      username: data.get("username"),
      displayName: data.get("displayName"),
      birthDate: data.get("birthDate") || null,
      acceptedTerms: data.get("acceptedTerms") === "on",
      email,
      password,
    });
    try {
      await apiSend("POST", "/api/auth/login", { email, password });
    } catch {
      openFresh(loginPath(returnTo));
      return;
    }
    openFresh(returnTo);
  });

  return (
    <form ref={formRef} className={form.form} onSubmit={onSubmit} onChange={onChange} method="post" noValidate>
      <Field label="Nome de exibição" hint="É o nome que aparece nas suas quests." error={fields.displayName}>
        {(control) => <input {...control} name="displayName" maxLength={60} autoComplete="name" />}
      </Field>
      <Field label="Username" hint="De 3 a 30 letras, números ou _" error={fields.username}>
        {(control) => (
          <input {...control} name="username" maxLength={30} autoComplete="username" autoCapitalize="none" spellCheck={false} />
        )}
      </Field>
      <Field label="Data de nascimento" hint="É preciso ter 18 anos ou mais." error={fields.birthDate}>
        {(control) => <input {...control} name="birthDate" type="date" autoComplete="bday" />}
      </Field>
      <Field label="E-mail" hint="Não aparece para outras pessoas." error={fields.email}>
        {(control) => <input {...control} name="email" type="email" maxLength={255} autoComplete="email" />}
      </Field>
      <Field label="Senha" hint="Pelo menos 10 caracteres." error={fields.password}>
        {(control) => <input {...control} name="password" type="password" autoComplete="new-password" />}
      </Field>
      <div>
        <label className={form.consent} data-invalid={fields.acceptedTerms ? "" : undefined}>
          <input
            type="checkbox"
            name="acceptedTerms"
            aria-invalid={fields.acceptedTerms ? true : undefined}
            aria-describedby={fields.acceptedTerms ? "aceite-erro" : undefined}
          />
          <span>
            Tenho 18 anos ou mais e li e aceito os{" "}
            <Link href="/termos" target="_blank">
              Termos de Uso
            </Link>{" "}
            e a{" "}
            <Link href="/privacidade" target="_blank">
              Política de Privacidade
            </Link>
            .
          </span>
        </label>
        {fields.acceptedTerms && (
          <p id="aceite-erro" className={form.error}>
            {fields.acceptedTerms}
          </p>
        )}
      </div>
      <FormMessage>{message}</FormMessage>
      <div>
        <button type="submit" className={`${button.button} ${button.primary} ${button.wide}`} disabled={pending}>
          {pending ? "Criando conta..." : "Criar conta"}
        </button>
      </div>
      <p className={form.footnote}>
        Já tem conta? <Link href={loginPath(returnTo)}>Entre</Link>.
      </p>
    </form>
  );
}
