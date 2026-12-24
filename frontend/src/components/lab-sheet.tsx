"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useEffect, useRef, useState, type FormEvent } from "react";
import { apiGet, apiSend } from "@/lib/api-client";
import { ApiError } from "@/lib/api-error";
import { formatDate } from "@/lib/format";
import { loginPath } from "@/lib/params";
import { formatWhen, fromLocalInput, MAX_NOTICE_DAYS, MIN_NOTICE_MINUTES, toLocalInput } from "@/lib/schedule";
import { LAB_TYPE_VALUES, type Lab, type LabType, type QuestSummary } from "@/lib/types";
import { LAB_TYPES } from "@/lib/vocabulary";
import sheet from "./answers-sheet.module.css";
import button from "./button.module.css";
import { Field, FormMessage } from "./field";
import form from "./form.module.css";
import { Icon } from "./icons";
import labStyles from "./lab-sheet.module.css";
import styles from "./wormhole.module.css";

type Props = { quest: QuestSummary | null; userId: string | null; onClose: () => void };

type Loaded = { status: "loading" } | { status: "error"; message: string } | { status: "ready"; labs: Lab[] };

export function LabSheet({ quest, userId, onClose }: Props) {
  const dialogRef = useRef<HTMLDialogElement>(null);
  const [shown, setShown] = useState(quest);
  if (quest && quest !== shown) {
    setShown(quest);
  }
  const open = quest !== null;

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
      className={sheet.sheet}
      aria-labelledby="labs-titulo"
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
      {shown && (
        <div className={sheet.inner}>
          <header className={sheet.header}>
            <div>
              <h2 id="labs-titulo">Laboratórios</h2>
              <p>{shown.title}</p>
            </div>
            <button type="button" className={sheet.close} onClick={onClose} aria-label="Fechar laboratórios">
              <Icon name="close" />
            </button>
          </header>
          {open && <LabBody key={shown.id} quest={shown} userId={userId} />}
        </div>
      )}
    </dialog>
  );
}

function LabBody({ quest, userId }: { quest: QuestSummary; userId: string | null }) {
  const [loaded, setLoaded] = useState<Loaded>({ status: "loading" });

  useEffect(() => {
    let active = true;
    apiGet<Lab[]>(`/api/quests/${quest.id}/labs`).then(
      (labs) => active && setLoaded({ status: "ready", labs }),
      (error) =>
        active && setLoaded({ status: "error", message: error instanceof ApiError ? error.message : "Não foi possível carregar os laboratórios." }),
    );
    return () => {
      active = false;
    };
  }, [quest.id]);

  const live = loaded.status === "ready" ? loaded.labs.filter((lab) => lab.status === "live") : [];
  const scheduled = loaded.status === "ready" ? loaded.labs.filter((lab) => lab.status === "scheduled") : [];
  const replays = loaded.status === "ready" ? loaded.labs.filter((lab) => lab.status === "ended") : [];

  return (
    <div className={`${sheet.body} ${styles.stack}`}>
      <p className={styles.hint}>Uma conversa ao vivo para pensar esta quest em grupo. Tudo fica gravado e vira um replay.</p>
      {userId ? (
        <Creator quest={quest} />
      ) : (
        <Link href={loginPath(`/quest/${quest.id}`)} className={`${button.button} ${button.primary}`}>
          Entrar para abrir um laboratório
        </Link>
      )}

      {loaded.status === "loading" && <p aria-busy="true">Carregando...</p>}
      {loaded.status === "error" && <p role="alert">{loaded.message}</p>}
      {loaded.status === "ready" && (
        <>
          <LabList title="Ao vivo agora" labs={live} empty="Nenhum laboratório ao vivo nesta quest." />
          {scheduled.length > 0 && <LabList title="Agendados" labs={scheduled} empty="" />}
          <LabList title="Replays" labs={replays} empty="Nenhum replay ainda." />
        </>
      )}
    </div>
  );
}

function LabList({ title, labs, empty }: { title: string; labs: Lab[]; empty: string }) {
  return (
    <section className={styles.section} aria-label={title}>
      <h3>{title}</h3>
      {labs.length === 0 ? (
        <p className={styles.empty}>{empty}</p>
      ) : (
        <ul className={styles.doors}>
          {labs.map((lab) => (
            <li key={lab.id}>
              <Link href={`/lab/${lab.id}`} className={styles.door}>
                <small>
                  {lab.status === "live" ? (
                    <b className={labStyles.live}>Ao vivo</b>
                  ) : lab.status === "scheduled" && lab.scheduledFor ? (
                    formatWhen(lab.scheduledFor)
                  ) : (
                    formatDate(lab.endedAt ?? lab.startedAt ?? "")
                  )}
                  {" · "}
                  {LAB_TYPES[lab.type].name} com {lab.host.displayName}
                  {lab.people.length > 1 ? ` e mais ${lab.people.length - 1}` : ""}
                </small>
                <span>{lab.title ?? (lab.status === "live" ? "Entrar no laboratório" : lab.status === "scheduled" ? "Ver laboratório agendado" : "Assistir ao replay")}</span>
                <Icon name="right" />
              </Link>
            </li>
          ))}
        </ul>
      )}
    </section>
  );
}

function Creator({ quest }: { quest: QuestSummary }) {
  const router = useRouter();
  const [type, setType] = useState<LabType>("explore");
  const [title, setTitle] = useState("");
  const [later, setLater] = useState(false);
  const [when, setWhen] = useState("");
  const [bounds] = useState(() => ({
    min: toLocalInput(new Date(Date.now() + (MIN_NOTICE_MINUTES + 1) * 60_000)),
    max: toLocalInput(new Date(Date.now() + MAX_NOTICE_DAYS * 86_400_000)),
  }));
  const [pending, setPending] = useState(false);
  const [message, setMessage] = useState("");
  const [whenError, setWhenError] = useState<string | undefined>();

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setMessage("");
    setWhenError(undefined);
    const scheduledFor = later ? fromLocalInput(when) : null;
    if (later && !scheduledFor) {
      setWhenError("Escolha o dia e a hora");
      return;
    }
    setPending(true);
    try {
      const lab = await apiSend<Lab>("POST", "/api/labs", { questId: quest.id, type, title: title.trim() || null, scheduledFor });
      router.push(`/lab/${lab.id}`);
    } catch (error) {
      if (error instanceof ApiError && error.fields.scheduledFor) {
        setWhenError(error.fields.scheduledFor);
      } else {
        setMessage(error instanceof ApiError ? error.message : "Não foi possível abrir o laboratório.");
      }
      setPending(false);
    }
  }

  return (
    <form className={styles.create} onSubmit={submit} noValidate aria-label="Abrir laboratório">
      <fieldset className={styles.relations}>
        <legend>Tipo de laboratório</legend>
        {LAB_TYPE_VALUES.map((option) => (
          <label key={option} className={styles.relation} title={LAB_TYPES[option].hint}>
            <input type="radio" name="lab-type" checked={type === option} onChange={() => setType(option)} />
            {LAB_TYPES[option].name}
          </label>
        ))}
      </fieldset>
      <p className={styles.hint}>{LAB_TYPES[type].hint}.</p>
      <Field label="Título (opcional)" hint="Sem título, o laboratório usa o da quest.">
        {(control) => <input {...control} value={title} maxLength={120} onChange={(event) => setTitle(event.target.value)} />}
      </Field>
      <fieldset className={styles.relations}>
        <legend>Quando</legend>
        <label className={styles.relation}>
          <input type="radio" name="lab-when" checked={!later} onChange={() => setLater(false)} />
          Agora
        </label>
        <label className={styles.relation}>
          <input type="radio" name="lab-when" checked={later} onChange={() => setLater(true)} />
          Agendar
        </label>
      </fieldset>
      {later && (
        <Field label="Dia e hora" hint="Horário de Brasília. Quem segue você recebe um aviso, e você é lembrado na hora." error={whenError}>
          {(control) => <input {...control} type="datetime-local" value={when} min={bounds.min} max={bounds.max} onChange={(event) => setWhen(event.target.value)} />}
        </Field>
      )}
      <FormMessage>{message}</FormMessage>
      <div className={form.actions}>
        <button type="submit" className={`${button.button} ${button.primary}`} disabled={pending}>
          {pending ? (later ? "Agendando..." : "Abrindo...") : later ? "Agendar laboratório" : "Abrir laboratório"}
        </button>
      </div>
    </form>
  );
}
