"use client";

import { useRouter } from "next/navigation";
import { useRef, useState } from "react";
import { apiSend } from "@/lib/api-client";
import { ANGLES, DEPTH_LEVELS, type Contribution, type DepthLevel } from "@/lib/types";
import { useSubmit } from "@/lib/use-submit";
import { ANGLE_NAMES, LEVELS } from "@/lib/vocabulary";
import button from "./button.module.css";
import { Field, FormMessage } from "./field";
import form from "./form.module.css";
import { RichText } from "./rich-text";

const MAX_SOURCES = 10;

type SourceDraft = { key: number; url: string; title: string };

export function ContributionComposer({ questId, level }: { questId: string; level: DepthLevel }) {
  const router = useRouter();
  const nextKey = useRef(1);
  const [open, setOpen] = useState(false);
  const [publishedLevel, setPublishedLevel] = useState<DepthLevel>();
  const [chosenLevel, setChosenLevel] = useState(level);
  const [body, setBody] = useState("");
  const [preview, setPreview] = useState(false);
  const [sources, setSources] = useState<SourceDraft[]>([]);

  const sourceRequired = LEVELS[chosenLevel].sourceRequired;
  const visibleSources = sourceRequired && sources.length === 0 ? [{ key: 0, url: "", title: "" }] : sources;

  const { formRef, onSubmit, pending, message, fields } = useSubmit(async (data) => {
    await apiSend<Contribution>("POST", `/api/quests/${questId}/contributions`, {
      depthLevel: chosenLevel,
      angle: data.get("angle"),
      body,
      sources: visibleSources.map(({ url, title }) => ({ url, title })),
    });
    setBody("");
    setSources([]);
    setPreview(false);
    setOpen(false);
    setPublishedLevel(chosenLevel);
    if (chosenLevel === level) {
      router.refresh();
    } else {
      router.push(`/quest/${questId}?nivel=${chosenLevel}`, { scroll: false });
    }
  });

  function changeSource(key: number, change: Partial<SourceDraft>) {
    setSources(visibleSources.map((source) => (source.key === key ? { ...source, ...change } : source)));
  }

  function openForm() {
    setChosenLevel(level);
    setPublishedLevel(undefined);
    setOpen(true);
  }

  if (!open) {
    return (
      <div className={form.actions}>
        <button type="button" className={`${button.button} ${button.primary}`} onClick={openForm}>
          Responder
        </button>
        <p role="status">{publishedLevel === level && "Resposta publicada."}</p>
      </div>
    );
  }

  return (
    <form ref={formRef} className={form.form} onSubmit={onSubmit} noValidate aria-label="Nova resposta">
      <Field label="Nível" hint={LEVELS[chosenLevel].description} error={fields.depthLevel}>
        {(control) => (
          <select {...control} value={chosenLevel} onChange={(event) => setChosenLevel(event.target.value as DepthLevel)}>
            {DEPTH_LEVELS.map((option) => (
              <option key={option} value={option}>
                {LEVELS[option].name}
              </option>
            ))}
          </select>
        )}
      </Field>

      <Field label="Ângulo" error={fields.angle}>
        {(control) => (
          <select {...control} name="angle" defaultValue="physics">
            {ANGLES.map((angle) => (
              <option key={angle} value={angle}>
                {ANGLE_NAMES[angle]}
              </option>
            ))}
          </select>
        )}
      </Field>

      <Field
        label="Sua resposta"
        hint="Para fórmulas, escreva entre cifrões: $E = mc^2$. Pule uma linha para abrir um parágrafo."
        error={fields.body}
      >
        {(control) => (
          <textarea
            {...control}
            rows={8}
            maxLength={20000}
            value={body}
            autoFocus
            onChange={(event) => setBody(event.target.value)}
          />
        )}
      </Field>
      {preview && (
        <section className={form.preview} aria-label="Prévia da resposta">
          {body.trim() ? <RichText text={body} /> : <p className={form.hint}>Escreva algo para ver a prévia.</p>}
        </section>
      )}

      <fieldset className={form.group}>
        <legend>{sourceRequired ? "Fontes" : "Fontes (opcional)"}</legend>
        {visibleSources.map((source, index) => (
          <div key={source.key} className={form.source}>
            <Field label="Link" error={fields[`sources[${index}].url`] ?? (index === 0 ? fields.sources : undefined)}>
              {(control) => (
                <input
                  {...control}
                  type="url"
                  inputMode="url"
                  maxLength={2048}
                  placeholder="https://"
                  value={source.url}
                  onChange={(event) => changeSource(source.key, { url: event.target.value })}
                />
              )}
            </Field>
            <Field label="Título (opcional)" error={fields[`sources[${index}].title`]}>
              {(control) => (
                <input
                  {...control}
                  maxLength={300}
                  value={source.title}
                  onChange={(event) => changeSource(source.key, { title: event.target.value })}
                />
              )}
            </Field>
            {!(sourceRequired && visibleSources.length === 1) && (
              <button
                type="button"
                className={`${button.button} ${button.plain}`}
                aria-label={`Remover a fonte ${index + 1}`}
                onClick={() => setSources(visibleSources.filter(({ key }) => key !== source.key))}
              >
                Remover
              </button>
            )}
          </div>
        ))}
        {visibleSources.length < MAX_SOURCES && (
          <div>
            <button
              type="button"
              className={`${button.button} ${button.plain}`}
              onClick={() => setSources([...visibleSources, { key: nextKey.current++, url: "", title: "" }])}
            >
              Adicionar fonte
            </button>
          </div>
        )}
      </fieldset>

      <FormMessage>{message}</FormMessage>
      <div className={form.actions}>
        <button type="submit" className={`${button.button} ${button.primary}`} disabled={pending}>
          {pending ? "Publicando..." : "Publicar resposta"}
        </button>
        <button type="button" className={`${button.button} ${button.quiet}`} aria-pressed={preview} onClick={() => setPreview(!preview)}>
          {preview ? "Fechar prévia" : "Ver prévia"}
        </button>
        <button type="button" className={`${button.button} ${button.plain}`} onClick={() => setOpen(false)} disabled={pending}>
          Cancelar
        </button>
      </div>
    </form>
  );
}
