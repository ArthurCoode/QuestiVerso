"use client";

import { useRouter } from "next/navigation";
import { useState } from "react";
import { apiSend } from "@/lib/api-client";
import { QUEST_TYPES, type Area, type Quest } from "@/lib/types";
import { useSubmit } from "@/lib/use-submit";
import { TYPES } from "@/lib/vocabulary";
import button from "./button.module.css";
import { Field, FormMessage } from "./field";
import form from "./form.module.css";

const MAX_AREAS = 3;

export function QuestForm({ areas }: { areas: Area[] }) {
  const router = useRouter();
  const [chosen, setChosen] = useState<string[]>([]);

  const { formRef, onSubmit, pending, message, fields } = useSubmit(async (data) => {
    const quest = await apiSend<Quest>("POST", "/api/quests", {
      title: data.get("title"),
      context: data.get("context"),
      type: data.get("type"),
      areas: chosen,
    });
    router.push(`/quest/${quest.id}`);
  });

  return (
    <form ref={formRef} className={form.form} onSubmit={onSubmit} noValidate>
      <Field label="Pergunta" hint="De 10 a 200 caracteres." error={fields.title}>
        {(control) => <input {...control} name="title" maxLength={200} autoComplete="off" />}
      </Field>

      <Field
        label="Contexto (opcional)"
        hint="O que torna essa pergunta intrigante? Fórmulas vão entre cifrões: $E = mc^2$."
        error={fields.context}
      >
        {(control) => <textarea {...control} name="context" rows={5} maxLength={5000} />}
      </Field>

      <fieldset className={form.group} aria-describedby={fields.type ? "type-error" : undefined}>
        <legend>Tipo</legend>
        <div className={form.options}>
          {QUEST_TYPES.map((type) => (
            <label key={type} className={form.option}>
              <input type="radio" name="type" value={type} data-invalid={fields.type ? true : undefined} />
              <span>
                {TYPES[type].name}
                <small>{TYPES[type].example}</small>
              </span>
            </label>
          ))}
        </div>
        {fields.type && (
          <p id="type-error" className={form.error}>
            {fields.type}
          </p>
        )}
      </fieldset>

      <fieldset className={form.group} aria-describedby={fields.areas ? "areas-hint areas-error" : "areas-hint"}>
        <legend>Áreas</legend>
        <p id="areas-hint" className={form.hint}>
          Escolha de 1 a {MAX_AREAS}.
        </p>
        <div className={form.options}>
          {areas.map((area) => {
            const checked = chosen.includes(area.slug);
            return (
              <label key={area.slug} className={form.option}>
                <input
                  type="checkbox"
                  checked={checked}
                  disabled={!checked && chosen.length >= MAX_AREAS}
                  data-invalid={fields.areas ? true : undefined}
                  onChange={() =>
                    setChosen(checked ? chosen.filter((slug) => slug !== area.slug) : [...chosen, area.slug])
                  }
                />
                <span>{area.name}</span>
              </label>
            );
          })}
        </div>
        {fields.areas && (
          <p id="areas-error" className={form.error}>
            {fields.areas}
          </p>
        )}
      </fieldset>

      <FormMessage>{message}</FormMessage>
      <div className={form.actions}>
        <button type="submit" className={`${button.button} ${button.primary}`} disabled={pending}>
          {pending ? "Publicando..." : "Publicar quest"}
        </button>
      </div>
    </form>
  );
}
