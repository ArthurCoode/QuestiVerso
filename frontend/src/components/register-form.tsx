"use client";

import Link from "next/link";
import { useState } from "react";
import { needsGuardian, type RegistrationRules } from "@/lib/age";
import { apiSend } from "@/lib/api-client";
import { openFresh } from "@/lib/navigation";
import { loginPath } from "@/lib/params";
import { useSubmit } from "@/lib/use-submit";
import button from "./button.module.css";
import { Field, FormMessage } from "./field";
import form from "./form.module.css";

export function RegisterForm({ returnTo, rules }: { returnTo: string; rules: RegistrationRules }) {
  const [birthDate, setBirthDate] = useState("");
  const guardian = needsGuardian(birthDate, rules);
  const { formRef, onSubmit, onChange, pending, message, fields } = useSubmit(async (data) => {
    const email = data.get("email");
    const password = data.get("password");
    await apiSend("POST", "/api/auth/register", {
      username: data.get("username"),
      displayName: data.get("displayName"),
      birthDate: data.get("birthDate") || null,
      acceptedTerms: data.get("acceptedTerms") === "on",
      guardianName: guardian ? data.get("guardianName") : null,
      guardianEmail: guardian ? data.get("guardianEmail") : null,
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
      <Field label="Nome de usuário" hint="De 3 a 30 letras, números ou _, sem espaços" error={fields.username}>
        {(control) => (
          <input {...control} name="username" maxLength={30} autoComplete="username" autoCapitalize="none" spellCheck={false} />
        )}
      </Field>
      <Field label="Data de nascimento" hint={`É preciso ter ${rules.minimumAge} anos ou mais.`} error={fields.birthDate}>
        {(control) => <input {...control} name="birthDate" type="date" autoComplete="bday" value={birthDate} onChange={(event) => setBirthDate(event.target.value)} />}
      </Field>
      {guardian && (
        <fieldset className={form.group}>
          <legend>Seu responsável</legend>
          <p className={form.footnote}>
            Quem tem menos de 18 anos precisa da autorização de um responsável. Mandamos um e-mail para ele, e sua conta fica privada e sem publicar até
            ele autorizar.
          </p>
          <Field label="Nome do responsável" error={fields.guardianName}>
            {(control) => <input {...control} name="guardianName" maxLength={120} autoComplete="off" />}
          </Field>
          <Field label="E-mail do responsável" error={fields.guardianEmail}>
            {(control) => <input {...control} name="guardianEmail" type="email" maxLength={255} autoComplete="off" />}
          </Field>
        </fieldset>
      )}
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
            {rules.minorsEnabled ? `Tenho ${rules.minimumAge} anos ou mais` : "Tenho 18 anos ou mais"} e li e aceito os{" "}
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
