"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useState } from "react";
import { apiSend } from "@/lib/api-client";
import { forgetDeck } from "@/lib/deck-store";
import { forgetLinks } from "@/lib/links-store";
import { jump, type Step } from "@/lib/trail";
import { QUEST_TYPES, type Area, type Quest, type QuestType } from "@/lib/types";
import { useSubmit } from "@/lib/use-submit";
import { TYPES } from "@/lib/vocabulary";
import button from "./button.module.css";
import { FormMessage } from "./field";
import styles from "./quest-composer.module.css";
import { QuestArt } from "./quest-art";

const MAX_AREAS = 3;
const MAX_TITLE = 200;

type Props = { areas: Area[]; editing?: Quest; origin?: Step };

export function QuestComposer({ areas, editing, origin }: Props) {
  const router = useRouter();
  const [title, setTitle] = useState(editing?.title ?? "");
  const [type, setType] = useState<QuestType>(editing?.type ?? "how_why");
  const [chosen, setChosen] = useState<string[]>(editing?.areas.map((area) => area.slug) ?? []);
  const [withContext, setWithContext] = useState(Boolean(editing?.context));

  const { formRef, onSubmit, pending, message, fields } = useSubmit(async (data) => {
    const content = { title, context: data.get("context") ?? "", type, areas: chosen };
    const quest = editing
      ? await apiSend<Quest>("PUT", `/api/quests/${editing.id}`, content)
      : await apiSend<Quest>("POST", "/api/quests", content);
    forgetDeck(quest.id);
    if (origin && !editing) {
      await apiSend("POST", `/api/quests/${origin.id}/links`, { to: quest.id, relation: "leads_to" }).then(
        () => {
          forgetLinks([origin.id]);
          jump(origin, { id: quest.id, title: quest.title });
        },
        () => undefined,
      );
    }
    router.push(`/quest/${quest.id}`);
  });

  return (
    <form
      ref={formRef}
      className={styles.composer}
      onSubmit={onSubmit}
      noValidate
      data-type={type}
      aria-label={editing ? "Editar quest" : "Nova quest"}
    >
      <QuestArt type={type} animate className={styles.art} />

      <div className={styles.question}>
        {origin && (
          <p className={styles.origin}>
            Nasce de <strong>{origin.title}</strong>
          </p>
        )}
        <label htmlFor="pergunta" className="visually-hidden">
          Pergunta
        </label>
        <textarea
          id="pergunta"
          name="title"
          value={title}
          onChange={(event) => setTitle(event.target.value)}
          maxLength={MAX_TITLE}
          rows={4}
          placeholder="Qual pergunta não sai da sua cabeça?"
          aria-describedby={fields.title ? "pergunta-ajuda pergunta-erro" : "pergunta-ajuda"}
          aria-invalid={fields.title ? true : undefined}
          autoComplete="off"
        />
        <p id="pergunta-ajuda" className={styles.hint}>
          {title.length}/{MAX_TITLE} · ao menos 10 caracteres
        </p>
        {fields.title && (
          <p id="pergunta-erro" className={styles.error}>
            {fields.title}
          </p>
        )}
      </div>

      <div className={styles.options}>
        {withContext ? (
          <div className={styles.context}>
            <label htmlFor="contexto">Contexto (opcional)</label>
            <textarea
              id="contexto"
              name="context"
              rows={3}
              maxLength={5000}
              autoFocus={!editing}
              defaultValue={editing?.context ?? undefined}
              placeholder="O que torna essa pergunta intrigante? Fórmulas vão entre cifrões: $E = mc^2$."
              aria-invalid={fields.context ? true : undefined}
              aria-describedby={fields.context ? "contexto-erro" : undefined}
            />
            {fields.context && (
              <p id="contexto-erro" className={styles.error}>
                {fields.context}
              </p>
            )}
          </div>
        ) : (
          <button type="button" className={styles.add} onClick={() => setWithContext(true)}>
            + Adicionar contexto
          </button>
        )}

        <fieldset className={styles.group} aria-describedby={fields.type ? "tipo-erro" : undefined}>
          <legend>Tipo</legend>
          <div className={styles.chips}>
            {QUEST_TYPES.map((option) => (
              <label key={option} className={styles.chip} title={TYPES[option].example}>
                <input
                  type="radio"
                  name="type"
                  value={option}
                  checked={type === option}
                  onChange={() => setType(option)}
                  data-invalid={fields.type ? true : undefined}
                />
                {TYPES[option].name}
              </label>
            ))}
          </div>
          {fields.type && (
            <p id="tipo-erro" className={styles.error}>
              {fields.type}
            </p>
          )}
        </fieldset>

        <fieldset className={styles.group} aria-describedby={fields.areas ? "areas-ajuda areas-erro" : "areas-ajuda"}>
          <legend>
            Áreas <span id="areas-ajuda">de 1 a {MAX_AREAS}</span>
          </legend>
          <div className={styles.chips}>
            {areas.map((area) => {
              const checked = chosen.includes(area.slug);
              return (
                <label key={area.slug} className={styles.chip}>
                  <input
                    type="checkbox"
                    checked={checked}
                    disabled={!checked && chosen.length >= MAX_AREAS}
                    data-invalid={fields.areas ? true : undefined}
                    onChange={() => setChosen(checked ? chosen.filter((slug) => slug !== area.slug) : [...chosen, area.slug])}
                  />
                  {area.name}
                </label>
              );
            })}
          </div>
          {fields.areas && (
            <p id="areas-erro" className={styles.error}>
              {fields.areas}
            </p>
          )}
        </fieldset>

        <FormMessage>{message}</FormMessage>
        <div className={styles.actions}>
          <button type="submit" className={`${button.button} ${button.primary} ${styles.publish}`} disabled={pending}>
            {editing ? (pending ? "Salvando..." : "Salvar alterações") : pending ? "Publicando..." : "Publicar quest"}
          </button>
          {editing && (
            <Link href={`/quest/${editing.id}`} className={`${button.button} ${button.plain} ${styles.publish}`}>
              Cancelar
            </Link>
          )}
        </div>
      </div>
    </form>
  );
}
