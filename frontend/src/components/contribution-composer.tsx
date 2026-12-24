"use client";

import { useId, useRef, useState } from "react";
import { apiSend } from "@/lib/api-client";
import { ApiError } from "@/lib/api-error";
import { ANGLES, DEPTH_LEVELS, type Contribution, type DepthLevel } from "@/lib/types";
import { useSubmit } from "@/lib/use-submit";
import { ANGLE_NAMES, LEVELS } from "@/lib/vocabulary";
import button from "./button.module.css";
import { Field, FormMessage } from "./field";
import form from "./form.module.css";
import { RichText } from "./rich-text";

const MAX_SOURCES = 10;
const MIN_BODY = 20;

function bodyProblem(body: string): string | null {
  return [...body.trim()].length < MIN_BODY ? `Escreva pelo menos ${MIN_BODY} caracteres` : null;
}

type SourceDraft = { key: number; url: string; title: string };

type Props = {
  questId: string;
  level: DepthLevel;
  editing?: Contribution;
  initialBody?: string;
  onCancel: () => void;
  onSaved: (level: DepthLevel) => void;
};

function draftsOf(contribution?: Contribution): SourceDraft[] {
  return (contribution?.sources ?? []).map((source, index) => ({ key: -index - 1, url: source.url, title: source.title ?? "" }));
}

export function ContributionComposer({ questId, level, editing, initialBody, onCancel, onSaved }: Props) {
  const id = useId();
  const nextKey = useRef(1);
  const [chosenLevel, setChosenLevel] = useState(editing?.depthLevel ?? level);
  const [body, setBody] = useState(editing?.body ?? initialBody ?? "");
  const [preview, setPreview] = useState(false);
  const [sources, setSources] = useState<SourceDraft[]>(() => draftsOf(editing));

  const sourceRequired = LEVELS[chosenLevel].sourceRequired;
  const visibleSources = sourceRequired && sources.length === 0 ? [{ key: 0, url: "", title: "" }] : sources;

  const { formRef, onSubmit, onChange, pending, message, fields } = useSubmit(async (data) => {
    const short = bodyProblem(body);
    if (short) {
      throw new ApiError(400, short, { body: short });
    }
    const content = {
      angle: data.get("angle"),
      body,
      sources: visibleSources.map(({ url, title }) => ({ url, title })),
    };
    if (editing) {
      await apiSend<Contribution>("PUT", `/api/contributions/${editing.id}`, content);
    } else {
      await apiSend<Contribution>("POST", `/api/quests/${questId}/contributions`, { depthLevel: chosenLevel, ...content });
    }
    onSaved(chosenLevel);
  });

  function changeSource(key: number, change: Partial<SourceDraft>) {
    setSources(visibleSources.map((source) => (source.key === key ? { ...source, ...change } : source)));
  }

  const levelHint = `${id}-nivel`;

  return (
    <form ref={formRef} className={form.form} onSubmit={onSubmit} onChange={onChange} noValidate aria-label={editing ? "Editar resposta" : "Nova resposta"}>
      <div className={form.pair}>
        <Field label="Nível" error={fields.depthLevel}>
          {(control) => (
            <select
              {...control}
              aria-describedby={[levelHint, control["aria-describedby"]].filter(Boolean).join(" ")}
              data-field="depthLevel" value={chosenLevel} disabled={Boolean(editing)} onChange={(event) => setChosenLevel(event.target.value as DepthLevel)}>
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
            <select {...control} name="angle" defaultValue={editing?.angle ?? "physics"}>
              {ANGLES.map((angle) => (
                <option key={angle} value={angle}>
                  {ANGLE_NAMES[angle]}
                </option>
              ))}
            </select>
          )}
        </Field>
      </div>
      <p id={levelHint} className={`${form.hint} ${form.pairHint}`}>
        {editing ? "O nível não muda depois de publicar." : LEVELS[chosenLevel].description}
      </p>

      <Field
        label="Sua resposta"
        hint={`Pelo menos ${MIN_BODY} caracteres. Para fórmulas, escreva entre cifrões: $E = mc^2$. Pule uma linha para abrir um parágrafo.`}
        error={fields.body}
      >
        {(control) => (
          <textarea
            {...control}
            data-field="body"
            rows={7}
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
                  data-field={`sources[${index}].url`}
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
                  data-field={`sources[${index}].title`}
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
          {editing ? (pending ? "Salvando..." : "Salvar alterações") : pending ? "Publicando..." : "Publicar resposta"}
        </button>
        <button type="button" className={`${button.button} ${button.quiet}`} aria-pressed={preview} onClick={() => setPreview(!preview)}>
          {preview ? "Fechar prévia" : "Ver prévia"}
        </button>
        <button type="button" className={`${button.button} ${button.plain}`} onClick={onCancel} disabled={pending}>
          Cancelar
        </button>
      </div>
    </form>
  );
}
