"use client";

import Image from "next/image";
import { useRouter } from "next/navigation";
import { useEffect, useId, useLayoutEffect, useRef, useState, useSyncExternalStore, type ChangeEvent, type ReactNode } from "react";
import { apiSend } from "@/lib/api-client";
import { ApiError } from "@/lib/api-error";
import { forgetDeck } from "@/lib/deck-store";
import { uploadImage } from "@/lib/image-upload";
import { forgetLinks } from "@/lib/links-store";
import { clearQuestDraft, readQuestDraft, saveQuestDraft, type QuestDraft } from "@/lib/quest-draft";
import { jump, type Step } from "@/lib/trail";
import { QUEST_TYPES, type Area, type Author, type Quest, type QuestType, type Video } from "@/lib/types";
import { useSubmit } from "@/lib/use-submit";
import { sendCaptions, uploadVideo, type VideoProgress } from "@/lib/video-upload";
import { TYPES } from "@/lib/vocabulary";
import sheet from "./answers-sheet.module.css";
import { Avatar } from "./avatar";
import button from "./button.module.css";
import { ConfirmDialog } from "./confirm-dialog";
import { Icon } from "./icons";
import styles from "./quest-composer.module.css";
import { QuestVideo } from "./quest-video";

const MAX_AREAS = 3;
const MAX_TITLE = 200;
const MIN_TITLE = 10;
const RING = 2 * Math.PI * 8;

type Props = { areas: Area[]; author: Author; editing?: Quest; origin?: Step; start?: { title: string; area: string | null }; draft?: QuestDraft | null };

type Picture = { id: string; url: string };

export function missingOf(title: string, type: QuestType | null, areas: string[]): string[] {
  const missing: string[] = [];
  if (title.trim().length < MIN_TITLE) {
    missing.push(`a pergunta (${MIN_TITLE}+ caracteres)`);
  }
  if (!type) {
    missing.push("o tipo");
  }
  if (areas.length === 0) {
    missing.push(`1 a ${MAX_AREAS} áreas`);
  }
  return missing;
}

export function pictureOf(image: string | null | undefined): Picture | null {
  const id = image?.split("/").pop();
  return image && id ? { id, url: image } : null;
}

function grow(field: HTMLTextAreaElement | null) {
  if (field) {
    field.style.height = "auto";
    if (!field.value) {
      field.dataset.rest = String(field.scrollHeight);
    }
    field.style.height = `${Math.max(field.scrollHeight, Number(field.dataset.rest ?? 0))}px`;
  }
}

const noChanges = () => () => undefined;

export function NewQuestComposer(props: Omit<Props, "editing" | "draft">) {
  const inBrowser = useSyncExternalStore(noChanges, () => true, () => false);
  return inBrowser && !props.start ? <DraftedComposer key="browser" {...props} /> : <QuestComposer key="server" {...props} />;
}

function DraftedComposer(props: Omit<Props, "editing" | "draft">) {
  const [draft] = useState(() => readQuestDraft(props.author.id));
  return <QuestComposer {...props} draft={draft} />;
}

export function QuestComposer({ areas, author, editing, origin, start, draft }: Props) {
  const router = useRouter();
  const id = useId();
  const titleRef = useRef<HTMLTextAreaElement>(null);
  const contextRef = useRef<HTMLTextAreaElement>(null);
  const [title, setTitle] = useState(editing?.title ?? start?.title ?? draft?.title ?? "");
  const [context, setContext] = useState(editing?.context ?? draft?.context ?? "");
  const [withContext, setWithContext] = useState(editing ? Boolean(editing.context) : Boolean(draft?.withContext));
  const [type, setType] = useState<QuestType | null>(
    editing?.type ?? (draft?.type && QUEST_TYPES.includes(draft.type) ? draft.type : null),
  );
  const [chosen, setChosen] = useState<string[]>(
    editing?.areas.map((area) => area.slug) ??
      (start?.area ? [start.area] : (draft?.areas ?? []).filter((slug) => areas.some((area) => area.slug === slug)).slice(0, MAX_AREAS)),
  );

  const keepsDraft = !editing && draft !== undefined;

  useEffect(() => {
    if (keepsDraft) {
      saveQuestDraft(author.id, { title, context, withContext, type, areas: chosen });
    }
  }, [keepsDraft, author.id, title, context, withContext, type, chosen]);
  const [picture, setPicture] = useState<Picture | null>(pictureOf(editing?.image));
  const [imageAlt, setImageAlt] = useState(editing?.imageAlt ?? "");
  const [uploading, setUploading] = useState(false);
  const [uploadError, setUploadError] = useState<string>();
  const [video, setVideo] = useState<Video | null>(editing?.video ?? null);
  const [videoProgress, setVideoProgress] = useState<VideoProgress | null>(null);
  const [captionStatus, setCaptionStatus] = useState("");
  const [picking, setPicking] = useState<"type" | "areas" | null>(null);
  const [leaving, setLeaving] = useState(false);
  const missing = missingOf(title, type, chosen);

  useLayoutEffect(() => {
    grow(titleRef.current);
  }, [title]);

  useLayoutEffect(() => {
    grow(contextRef.current);
  }, [context, withContext]);

  const { formRef, onSubmit, onChange, pending, message, fields } = useSubmit(async () => {
    const content = {
      title,
      context: withContext ? context : "",
      type,
      areas: chosen,
      imageId: picture?.id ?? null,
      imageAlt: picture ? imageAlt : null,
      videoId: video?.id ?? null,
    };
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
    if (!editing) {
      clearQuestDraft(author.id);
    }
    router.push(`/quest/${quest.id}`);
  });

  async function attach(event: ChangeEvent<HTMLInputElement>) {
    const file = event.target.files?.[0];
    event.target.value = "";
    if (!file) {
      return;
    }
    setUploading(true);
    setUploadError(undefined);
    try {
      const uploaded = await uploadImage(file, "quest");
      setPicture({ id: uploaded.id, url: uploaded.url });
      setVideo(null);
    } catch (error) {
      setUploadError(error instanceof ApiError ? error.message : "Não foi possível enviar a imagem.");
    } finally {
      setUploading(false);
    }
  }

  async function attachVideo(event: ChangeEvent<HTMLInputElement>) {
    const file = event.target.files?.[0];
    event.target.value = "";
    if (!file) {
      return;
    }
    setUploadError(undefined);
    setCaptionStatus("");
    try {
      const ready = await uploadVideo(file, setVideoProgress);
      setVideo(ready);
      setPicture(null);
      setImageAlt("");
    } catch (error) {
      setUploadError(error instanceof ApiError ? error.message : "Não foi possível enviar o vídeo.");
    } finally {
      setVideoProgress(null);
    }
  }

  async function attachCaptions(event: ChangeEvent<HTMLInputElement>) {
    const file = event.target.files?.[0];
    event.target.value = "";
    if (!file || !video) {
      return;
    }
    setCaptionStatus("Enviando legenda...");
    try {
      setVideo(await sendCaptions(video.id, file));
      setCaptionStatus("Legenda adicionada.");
    } catch (error) {
      setCaptionStatus(error instanceof ApiError ? error.message : "Não foi possível enviar a legenda.");
    }
  }

  function toggleContext() {
    if (withContext) {
      setWithContext(false);
      setContext("");
    } else {
      setWithContext(true);
      requestAnimationFrame(() => contextRef.current?.focus());
    }
  }

  function cancel() {
    const written = Boolean(title.trim() || context.trim() || type || chosen.length || picture || video || uploading || videoProgress);
    if (!editing && written) {
      setLeaving(true);
      return;
    }
    leave();
  }

  function leave() {
    if (!editing) {
      clearQuestDraft(author.id);
    }
    if (editing) {
      router.push(`/quest/${editing.id}`);
    } else if (window.history.length > 1) {
      router.back();
    } else {
      router.push("/");
    }
  }

  const typeName = type ? TYPES[type].name : null;
  const chosenAreas = areas.filter((area) => chosen.includes(area.slug));
  const problem = uploadError ?? fields.title ?? fields.context ?? fields.type ?? fields.areas ?? fields.imageId ?? fields.imageAlt ?? fields.videoId ?? message;
  const sendingVideo = videoProgress !== null;
  const left = MAX_TITLE - title.length;

  return (
    <form ref={formRef} className={styles.composer} onSubmit={onSubmit} onChange={onChange} noValidate aria-label={editing ? "Editar quest" : "Nova quest"}>
      <header className={styles.bar}>
        <button type="button" className={styles.cancel} onClick={cancel}>
          Cancelar
        </button>
        <button type="submit" className={`${button.button} ${button.primary} ${button.small}`} disabled={pending || uploading || sendingVideo || missing.length > 0}>
          {editing ? (pending ? "Salvando..." : "Salvar") : pending ? "Publicando..." : "Publicar"}
        </button>
      </header>

      <div className={styles.body}>
        <div className={styles.write}>
          <Avatar name={author.displayName} src={author.avatar} />
          <div className={styles.fields}>
            {origin && (
              <p className={styles.origin}>
                <Icon name="wormhole" />
                <span>
                  Nasce de <strong>{origin.title}</strong>
                </span>
              </p>
            )}
            <label htmlFor={`${id}-pergunta`} className="visually-hidden">
              Pergunta
            </label>
            <textarea
              ref={titleRef}
              id={`${id}-pergunta`}
              data-field="title"
              className={styles.title}
              value={title}
              onChange={(event) => setTitle(event.target.value)}
              maxLength={MAX_TITLE}
              rows={2}
              placeholder="Qual pergunta não sai da sua cabeça?"
              aria-invalid={fields.title ? true : undefined}
              aria-describedby={fields.title ? `${id}-erro` : undefined}
              autoFocus={!editing}
              autoComplete="off"
            />
            {withContext && (
              <>
                <label htmlFor={`${id}-contexto`} className="visually-hidden">
                  Contexto (opcional)
                </label>
                <textarea
                  ref={contextRef}
                  id={`${id}-contexto`}
                  data-field="context"
                  className={styles.context}
                  value={context}
                  onChange={(event) => setContext(event.target.value)}
                  rows={1}
                  maxLength={5000}
                  placeholder="Contexto (opcional). Fórmulas vão entre cifrões: $E = mc^2$"
                  aria-invalid={fields.context ? true : undefined}
                  aria-describedby={fields.context ? `${id}-erro` : undefined}
                />
              </>
            )}

            {(picture || uploading) && (
              <div className={styles.picture} aria-busy={uploading}>
                {picture && (
                  <Image src={picture.url} alt={imageAlt} fill unoptimized sizes="(min-width: 56rem) 30rem, 80vw" className={styles.photo} />
                )}
                <p className={styles.preview}>{uploading ? "Enviando imagem..." : title.trim() || "Sua pergunta aparece aqui, por cima da imagem"}</p>
                {picture && !uploading && (
                  <button
                    type="button"
                    className={styles.remove}
                    onClick={() => {
                      setPicture(null);
                      setImageAlt("");
                    }}
                    aria-label="Tirar imagem"
                  >
                    <Icon name="close" />
                  </button>
                )}
              </div>
            )}

            {(video || videoProgress) && (
              <div className={styles.video}>
                {videoProgress ? (
                  <div className={styles.videoProgress} role="status">
                    <span>
                      {videoProgress.stage === "checking"
                        ? "Conferindo o vídeo..."
                        : videoProgress.stage === "sending"
                          ? `Enviando o vídeo... ${videoProgress.percent}%`
                          : "Convertendo para tocar leve no celular..."}
                    </span>
                    <progress max={100} value={videoProgress.stage === "converting" ? undefined : videoProgress.percent} aria-label="Andamento do vídeo" />
                  </div>
                ) : (
                  video && (
                    <>
                      <QuestVideo video={video} title={title.trim() || "Prévia do vídeo"} />
                      <div className={styles.videoTools}>
                        <label className={styles.chip}>
                          <input type="file" accept=".vtt,.srt,text/vtt" className="visually-hidden" onChange={attachCaptions} aria-label="Adicionar legenda" />
                          <Icon name="captions" />
                          {video.captions ? "Trocar legenda" : "Adicionar legenda (.vtt ou .srt)"}
                        </label>
                        <button type="button" className={styles.chip} onClick={() => setVideo(null)} aria-label="Tirar vídeo">
                          <Icon name="close" />
                          Tirar vídeo
                        </button>
                      </div>
                      <p role="status" className={styles.missing}>
                        {captionStatus}
                      </p>
                    </>
                  )
                )}
              </div>
            )}

            {picture && (
              <div className={styles.alt}>
                <label htmlFor={`${id}-descricao`}>
                  Descreva a imagem <span>para quem usa leitor de tela e para os buscadores</span>
                </label>
                <input
                  id={`${id}-descricao`}
                  data-field="imageAlt"
                  value={imageAlt}
                  onChange={(event) => setImageAlt(event.target.value)}
                  maxLength={300}
                  placeholder="Ex.: pôr do sol alaranjado refletido no mar"
                  aria-invalid={fields.imageAlt ? true : undefined}
                  aria-describedby={fields.imageAlt ? `${id}-erro` : undefined}
                  autoComplete="off"
                />
              </div>
            )}

            <div className={styles.chips}>
              <button type="button" className={styles.chip} data-filled={typeName ? "" : undefined} onClick={() => setPicking("type")}>
                {typeName ?? "Tipo"}
              </button>
              {chosenAreas.length > 0 ? (
                chosenAreas.map((area) => (
                  <button key={area.slug} type="button" className={styles.chip} data-area="" onClick={() => setPicking("areas")}>
                    {area.name}
                  </button>
                ))
              ) : (
                <button type="button" className={styles.chip} onClick={() => setPicking("areas")}>
                  Áreas
                </button>
              )}
            </div>

            <p className={styles.missing}>
              {missing.length > 0 ? (
                <>
                  Falta: <b>{missing.join(", ")}</b>
                </>
              ) : (
                "Pronto para publicar."
              )}
            </p>
            {problem && (
              <p id={`${id}-erro`} className={styles.error} role="alert">
                {problem}
              </p>
            )}
          </div>
        </div>
      </div>

      <footer className={styles.tools}>
        <div className={styles.toolRow}>
          <label className={styles.tool} title="Adicionar imagem">
            <input type="file" accept="image/*" className="visually-hidden" onChange={attach} disabled={uploading} aria-label="Adicionar imagem" />
            <Icon name="image" />
          </label>
          <label className={styles.tool} title="Adicionar vídeo" data-busy={sendingVideo ? "" : undefined}>
            <input
              type="file"
              accept="video/mp4,video/webm,video/quicktime"
              className="visually-hidden"
              onChange={attachVideo}
              disabled={sendingVideo}
              aria-label="Adicionar vídeo"
            />
            <Icon name="video" />
          </label>
          <button type="button" className={styles.tool} aria-pressed={withContext} aria-label="Adicionar contexto" onClick={toggleContext}>
            <Icon name="text" />
          </button>
          <button type="button" className={styles.tool} aria-label="Escolher tipo" onClick={() => setPicking("type")}>
            <Icon name="help" />
          </button>
          <button type="button" className={styles.tool} aria-label="Escolher áreas" onClick={() => setPicking("areas")}>
            <Icon name="tag" />
          </button>
          <span className={styles.count} aria-hidden="true">
            {left <= 20 && <span>{left}</span>}
            <svg viewBox="0 0 20 20" className={styles.ring}>
              <circle cx="10" cy="10" r="8" className={styles.track} />
              <circle cx="10" cy="10" r="8" className={styles.fill} strokeDasharray={`${(title.length / MAX_TITLE) * RING} ${RING}`} />
            </svg>
          </span>
        </div>
      </footer>

      <Picker open={picking === "type"} title="Que tipo de pergunta?" onClose={() => setPicking(null)}>
        <div role="radiogroup" aria-label="Tipo" className={styles.options}>
          {QUEST_TYPES.map((option) => (
            <label key={option} className={styles.option}>
              <input
                type="radio"
                name="type"
                checked={type === option}
                onChange={() => {
                  setType(option);
                  setPicking(null);
                }}
              />
              <span>
                {TYPES[option].name}
                <small>Ex.: {TYPES[option].example}</small>
              </span>
            </label>
          ))}
        </div>
      </Picker>

      <Picker open={picking === "areas"} title={`Áreas (até ${MAX_AREAS})`} onClose={() => setPicking(null)}>
        <div className={styles.areaList} role="group" aria-label="Áreas">
          {areas.map((area) => {
            const checked = chosen.includes(area.slug);
            return (
              <label key={area.slug} className={styles.area}>
                <input
                  type="checkbox"
                  data-field="areas"
                  checked={checked}
                  disabled={!checked && chosen.length >= MAX_AREAS}
                  onChange={() => setChosen(checked ? chosen.filter((slug) => slug !== area.slug) : [...chosen, area.slug])}
                />
                {area.name}
              </label>
            );
          })}
        </div>
        <button type="button" className={`${button.button} ${button.primary} ${button.wide}`} onClick={() => setPicking(null)}>
          Pronto
        </button>
      </Picker>

      <ConfirmDialog
        open={leaving}
        title="Descartar esta quest?"
        text="O que você escreveu até aqui será apagado deste aparelho."
        confirmLabel="Descartar"
        pendingLabel="Descartando..."
        onConfirm={async () => {
          leave();
          return null;
        }}
        onClose={() => setLeaving(false)}
      />
    </form>
  );
}

function Picker({ open, title, onClose, children }: { open: boolean; title: string; onClose: () => void; children: ReactNode }) {
  const dialogRef = useRef<HTMLDialogElement>(null);

  useEffect(() => {
    const dialog = dialogRef.current;
    if (open && dialog && !dialog.open) {
      dialog.showModal();
    } else if (!open && dialog?.open) {
      dialog.close();
    }
  }, [open]);

  return (
    <dialog
      ref={dialogRef}
      className={`${sheet.sheet} ${styles.picker}`}
      aria-label={title}
      onCancel={(event) => {
        event.preventDefault();
        onClose();
      }}
      onClick={(event) => {
        if (event.target === event.currentTarget) {
          onClose();
        }
      }}
    >
      <div className={sheet.inner}>
        <header className={sheet.header}>
          <div>
            <h2>{title}</h2>
          </div>
          <button type="button" className={sheet.close} onClick={onClose} aria-label={`Fechar: ${title}`}>
            <Icon name="close" />
          </button>
        </header>
        <div className={`${sheet.body} ${styles.pickerBody}`}>{children}</div>
      </div>
    </dialog>
  );
}
