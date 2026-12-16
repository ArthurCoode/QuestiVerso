"use client";

import { useRouter } from "next/navigation";
import { useState } from "react";
import { apiSend } from "@/lib/api-client";
import type { Profile } from "@/lib/types";
import { useSubmit } from "@/lib/use-submit";
import button from "./button.module.css";
import { Field, FormMessage } from "./field";
import form from "./form.module.css";

const MAX_BIO = 300;

export function ProfileForm({ displayName, bio }: { displayName: string; bio: string | null }) {
  const router = useRouter();
  const [text, setText] = useState(bio ?? "");
  const [saved, setSaved] = useState(false);

  const { formRef, onSubmit, pending, message, fields } = useSubmit(async (data) => {
    setSaved(false);
    await apiSend<Profile>("PUT", "/api/me/profile", { displayName: data.get("displayName"), bio: text });
    setSaved(true);
    router.refresh();
  });

  return (
    <form ref={formRef} className={form.form} onSubmit={onSubmit} noValidate aria-label="Editar perfil">
      <Field label="Nome de exibição" error={fields.displayName}>
        {(control) => <input {...control} name="displayName" defaultValue={displayName} maxLength={60} autoComplete="name" />}
      </Field>
      <Field label="Bio" hint={`${text.length}/${MAX_BIO} · conte o que te deixa curioso.`} error={fields.bio}>
        {(control) => (
          <textarea {...control} rows={3} maxLength={MAX_BIO} value={text} onChange={(event) => setText(event.target.value)} />
        )}
      </Field>
      <FormMessage>{message}</FormMessage>
      <p role="status" className={form.hint}>
        {saved ? "Perfil atualizado." : ""}
      </p>
      <div className={form.actions}>
        <button type="submit" className={`${button.button} ${button.primary}`} disabled={pending}>
          {pending ? "Salvando..." : "Salvar perfil"}
        </button>
      </div>
    </form>
  );
}
