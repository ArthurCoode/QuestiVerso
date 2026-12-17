"use client";

import Link from "next/link";
import { useState } from "react";
import { apiSend } from "@/lib/api-client";
import { ApiError } from "@/lib/api-error";
import type { Author } from "@/lib/types";
import { useSubmit } from "@/lib/use-submit";
import { Avatar } from "./avatar";
import button from "./button.module.css";
import { Field, FormMessage } from "./field";
import form from "./form.module.css";
import styles from "./account-security.module.css";

export function PasswordForm() {
  const [saved, setSaved] = useState(0);
  const { formRef, onSubmit, onChange, pending, message, fields } = useSubmit(async (data) => {
    await apiSend("PUT", "/api/me/password", {
      currentPassword: data.get("currentPassword"),
      newPassword: data.get("newPassword"),
    });
    setSaved((count) => count + 1);
  });

  return (
    <form ref={formRef} className={form.form} onSubmit={onSubmit} onChange={onChange} noValidate aria-label="Trocar a senha">
      <Field label="Senha atual" error={fields.currentPassword}>
        {(control) => <input key={saved} {...control} name="currentPassword" type="password" autoComplete="current-password" />}
      </Field>
      <Field label="Nova senha" hint="Pelo menos 10 caracteres." error={fields.newPassword}>
        {(control) => <input key={saved} {...control} name="newPassword" type="password" autoComplete="new-password" minLength={10} />}
      </Field>
      <FormMessage>{message}</FormMessage>
      <p role="status" className={form.hint}>
        {saved > 0 ? "Senha trocada. Os outros aparelhos saíram da sua conta." : ""}
      </p>
      <div className={form.actions}>
        <button type="submit" className={`${button.button} ${button.primary}`} disabled={pending}>
          {pending ? "Trocando..." : "Trocar senha"}
        </button>
      </div>
    </form>
  );
}

export function OtherSessionsButton() {
  const [state, setState] = useState<{ pending: boolean; text: string }>({ pending: false, text: "" });

  async function endOthers() {
    setState({ pending: true, text: "" });
    try {
      await apiSend("DELETE", "/api/me/sessions");
      setState({ pending: false, text: "Pronto. Só este aparelho continua na sua conta." });
    } catch (error) {
      setState({ pending: false, text: error instanceof ApiError ? error.message : "Não foi possível agora. Tente de novo." });
    }
  }

  return (
    <div className={styles.row}>
      <button type="button" className={`${button.button} ${button.quiet}`} onClick={endOthers} disabled={state.pending}>
        {state.pending ? "Saindo..." : "Sair dos outros aparelhos"}
      </button>
      <p role="status" className={form.hint}>
        {state.text}
      </p>
    </div>
  );
}

export function BlockedPeople({ people }: { people: Author[] }) {
  const [list, setList] = useState(people);
  const [error, setError] = useState("");

  async function unblock(person: Author) {
    setError("");
    try {
      await apiSend("DELETE", `/api/users/${encodeURIComponent(person.username)}/block`);
      setList((current) => current.filter((item) => item.id !== person.id));
    } catch (failure) {
      setError(failure instanceof ApiError ? failure.message : "Não foi possível desbloquear agora.");
    }
  }

  if (list.length === 0) {
    return <p className={form.hint}>Você não bloqueou ninguém.</p>;
  }

  return (
    <>
      <ul className={styles.people} aria-label="Pessoas bloqueadas">
        {list.map((person) => (
          <li key={person.id}>
            <Link href={`/u/${person.username}`} className={styles.person}>
              <Avatar name={person.displayName} src={person.avatar} />
              <span>
                {person.displayName}
                <small>@{person.username}</small>
              </span>
            </Link>
            <button
              type="button"
              className={`${button.button} ${button.quiet} ${button.small}`}
              onClick={() => unblock(person)}
              aria-label={`Desbloquear ${person.displayName}`}
            >
              Desbloquear
            </button>
          </li>
        ))}
      </ul>
      <p role="status" className={form.error}>
        {error}
      </p>
    </>
  );
}
