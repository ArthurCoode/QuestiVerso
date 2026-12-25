"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useEffect, useId, useRef, useState } from "react";
import { apiSend } from "@/lib/api-client";
import { formatDate, plural } from "@/lib/format";
import { ApiError } from "@/lib/api-error";
import type { ModerationAction, ModerationEntry, QueueItem, ReportReason, ReportTarget, PlannedDay, SiteSetting, TeamMember } from "@/lib/types";
import { useSubmit } from "@/lib/use-submit";
import { MODERATION_ACTIONS, REPORT_REASONS, REPORT_TARGETS } from "@/lib/vocabulary";
import { Avatar } from "./avatar";
import { DailyPlan } from "./daily-plan";
import { MediaReview, Transparency } from "./safety-review";
import type { MediaReviewItem } from "@/lib/guardian";
import button from "./button.module.css";
import confirm from "./confirm-dialog.module.css";
import { Field, FormMessage } from "./field";
import form from "./form.module.css";
import styles from "./moderation.module.css";

type Pending = { action: ModerationAction; type: ReportTarget; id: string; label: string };

const ACTION_TITLES: Record<ModerationAction, string> = {
  hide_content: "Esconder",
  restore_content: "Restaurar",
  suspend_user: "Suspender",
  unsuspend_user: "Reativar a conta",
  warn_user: "Avisar",
  end_lab: "Encerrar o laboratório",
  dismiss_report: "Descartar as denúncias",
  remove_image: "Remover só a imagem",
  remove_video: "Remover só o vídeo",
};

const SUSPENSIONS = [
  { days: 1, label: "1 dia" },
  { days: 7, label: "7 dias" },
  { days: 30, label: "30 dias" },
  { days: null, label: "Para sempre" },
];

type Props = {
  queue: QueueItem[];
  history: ModerationEntry[];
  team: TeamMember[] | null;
  plan: PlannedDay[];
  media: MediaReviewItem[];
  settings: SiteSetting[] | null;
};

export function ModerationPanel({ queue, history, team, plan, media, settings }: Props) {
  const router = useRouter();
  const [tab, setTab] = useState<"queue" | "media" | "history" | "team" | "daily" | "transparency">("queue");
  const [pending, setPending] = useState<Pending | null>(null);
  const [done, setDone] = useState("");

  return (
    <div className={styles.page}>
      <header className={styles.header}>
        <h1>Moderação</h1>
        <p>Denúncias abertas, com as que envolvem adolescentes no topo. Toda ação fica registrada no histórico.</p>
        <nav className={styles.tabs} aria-label="Moderação">
          <button type="button" aria-pressed={tab === "queue"} onClick={() => setTab("queue")}>
            Fila <span>{queue.length}</span>
          </button>
          <button type="button" aria-pressed={tab === "media"} onClick={() => setTab("media")}>
            Mídia <span>{media.length}</span>
          </button>
          <button type="button" aria-pressed={tab === "history"} onClick={() => setTab("history")}>
            Histórico
          </button>
          <button type="button" aria-pressed={tab === "daily"} onClick={() => setTab("daily")}>
            Pergunta do dia
          </button>
          <button type="button" aria-pressed={tab === "transparency"} onClick={() => setTab("transparency")}>
            Transparência
          </button>
          {team && (
            <button type="button" aria-pressed={tab === "team"} onClick={() => setTab("team")}>
              Equipe
            </button>
          )}
        </nav>
        <p role="status" className={styles.done}>
          {done}
        </p>
      </header>

      {tab === "queue" ? (
        queue.length === 0 ? (
          <p className={styles.empty}>Nenhuma denúncia aberta. Tudo em ordem por aqui.</p>
        ) : (
          <ul className={styles.list} aria-label="Denúncias abertas">
            {queue.map((item) => (
              <li key={`${item.targetType}:${item.targetId}`}>
                <QueueCard item={item} onAct={setPending} />
              </li>
            ))}
          </ul>
        )
      ) : tab === "media" ? (
        <MediaReview items={media} onDone={setDone} />
      ) : tab === "transparency" ? (
        <Transparency />
      ) : tab === "daily" ? (
        <DailyPlan
          days={plan}
          onDone={(text) => {
            setDone(text);
            router.refresh();
          }}
        />
      ) : tab === "team" && team ? (
        <Team
          members={team}
          settings={settings ?? []}
          onDone={(text) => {
            setDone(text);
            router.refresh();
          }}
        />
      ) : (
        <History entries={history} />
      )}

      <ActionDialog
        pending={pending}
        onClose={() => setPending(null)}
        onDone={(text) => {
          setPending(null);
          setDone(text);
          router.refresh();
        }}
      />
    </div>
  );
}

function QueueCard({ item, onAct }: { item: QueueItem; onAct: (pending: Pending) => void }) {
  const { preview } = item;
  const content = item.targetType !== "user";
  const suspended = preview.suspendedUntil !== null && new Date(preview.suspendedUntil) > new Date();
  const act = (action: ModerationAction, type: ReportTarget = item.targetType, id = item.targetId, label = preview.title) =>
    onAct({ action, type, id, label });
  const author = preview.author;

  return (
    <article className={styles.card} data-priority={item.priority ? "" : undefined} aria-label={`${REPORT_TARGETS[item.targetType]}: ${preview.title}`}>
      <p className={styles.kicker}>
        <span>{REPORT_TARGETS[item.targetType]}</span>
        {item.priority && <span className={styles.priority}>Prioridade: adolescente</span>}
        {preview.hidden && <span className={styles.hidden}>Fora do ar</span>}
        {suspended && <span className={styles.hidden}>Suspensa</span>}
        <span className={styles.count}>{plural(item.reports, "denúncia", "denúncias")}</span>
      </p>
      <h2>
        <Link href={preview.link}>{preview.title}</Link>
      </h2>
      {preview.text && <p className={styles.text}>{preview.text}</p>}
      {preview.image && (
        // eslint-disable-next-line @next/next/no-img-element
        <img className={styles.image} src={preview.image} alt={preview.imageAlt ?? "Imagem denunciada"} loading="lazy" />
      )}
      {preview.video && <video className={styles.image} src={preview.video} controls muted playsInline preload="metadata" aria-label="Vídeo denunciado" />}
      <Link href={`/u/${author.username}`} className={styles.author}>
        <Avatar name={author.displayName} src={author.avatar} />
        <span>
          {author.displayName} <small>@{author.username}</small>
        </span>
      </Link>
      <ul className={styles.reasons} aria-label="Motivos">
        {Object.entries(item.reasons).map(([reason, total]) => (
          <li key={reason}>
            {REPORT_REASONS[reason as ReportReason]?.name ?? reason} <b>{total}</b>
          </li>
        ))}
      </ul>
      {item.latest.some((report) => report.details) && (
        <ul className={styles.details} aria-label="O que disseram">
          {item.latest
            .filter((report) => report.details)
            .map((report, index) => (
              <li key={index}>
                “{report.details}” <small>@{report.reporter} · {formatDate(report.at)}</small>
              </li>
            ))}
        </ul>
      )}
      <div className={styles.actions}>
        {content &&
          (preview.hidden ? (
            <button type="button" className={`${button.button} ${button.quiet} ${button.small}`} onClick={() => act("restore_content")}>
              Restaurar
            </button>
          ) : (
            <button type="button" className={`${button.button} ${button.primary} ${button.small}`} onClick={() => act("hide_content")}>
              Esconder
            </button>
          ))}
        {preview.image && (
          <button type="button" className={`${button.button} ${button.quiet} ${button.small}`} onClick={() => act("remove_image")}>
            Remover imagem
          </button>
        )}
        {preview.video && (
          <button type="button" className={`${button.button} ${button.quiet} ${button.small}`} onClick={() => act("remove_video")}>
            Remover vídeo
          </button>
        )}
        {item.targetType === "lab" && preview.text === "Ao vivo agora" && (
          <button type="button" className={`${button.button} ${button.quiet} ${button.small}`} onClick={() => act("end_lab")}>
            Encerrar
          </button>
        )}
        {suspended ? (
          <button
            type="button"
            className={`${button.button} ${button.quiet} ${button.small}`}
            onClick={() => act("unsuspend_user", "user", author.id, `@${author.username}`)}
          >
            Reativar conta
          </button>
        ) : (
          <button
            type="button"
            className={`${button.button} ${button.quiet} ${button.small}`}
            onClick={() => act("suspend_user", "user", author.id, `@${author.username}`)}
          >
            {content ? "Suspender autor" : "Suspender"}
          </button>
        )}
        <button
          type="button"
          className={`${button.button} ${button.quiet} ${button.small}`}
          onClick={() => act("warn_user", "user", author.id, `@${author.username}`)}
        >
          {content ? "Avisar autor" : "Avisar"}
        </button>
        <button type="button" className={`${button.button} ${button.plain} ${button.small}`} onClick={() => act("dismiss_report")}>
          Descartar
        </button>
      </div>
      <p className={styles.when}>
        Primeira denúncia em {formatDate(item.firstAt)}
        {item.reports > 1 && `, última em ${formatDate(item.lastAt)}`}
      </p>
    </article>
  );
}

function ActionDialog({ pending, onClose, onDone }: { pending: Pending | null; onClose: () => void; onDone: (text: string) => void }) {
  const dialogRef = useRef<HTMLDialogElement>(null);
  const [shown, setShown] = useState(pending);
  if (pending && pending !== shown) {
    setShown(pending);
  }
  const open = pending !== null;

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
      className={confirm.confirm}
      aria-label="Confirmar ação"
      onCancel={(event) => {
        event.preventDefault();
        onClose();
      }}
    >
      {shown && open && <ActionForm key={`${shown.action}:${shown.id}`} pending={shown} onClose={onClose} onDone={onDone} />}
    </dialog>
  );
}

function ActionForm({ pending, onClose, onDone }: { pending: Pending; onClose: () => void; onDone: (text: string) => void }) {
  const id = useId();
  const [days, setDays] = useState<number | null>(7);
  const suspending = pending.action === "suspend_user";
  const { formRef, onSubmit, onChange, pending: sending, message, fields } = useSubmit(async (data) => {
    await apiSend("POST", "/api/mod/actions", {
      action: pending.action,
      targetType: pending.type,
      targetId: pending.id,
      note: data.get("note"),
      days: suspending ? days : null,
    });
    onDone(`${MODERATION_ACTIONS[pending.action] ?? "Feito"}: ${pending.label}`);
  });

  return (
    <form ref={formRef} onSubmit={onSubmit} onChange={onChange} noValidate aria-labelledby={`${id}-titulo`} className={styles.form}>
      <div>
        <h2 id={`${id}-titulo`}>{ACTION_TITLES[pending.action]}</h2>
        <p className={form.hint}>{pending.label}</p>
      </div>
      {suspending && (
        <fieldset className={styles.days}>
          <legend>Por quanto tempo?</legend>
          {SUSPENSIONS.map((option) => (
            <label key={option.label}>
              <input type="radio" name="days" checked={days === option.days} onChange={() => setDays(option.days)} />
              {option.label}
            </label>
          ))}
        </fieldset>
      )}
      <Field label="Nota para o histórico (opcional)" error={fields.note}>
        {(control) => <textarea {...control} name="note" rows={2} maxLength={1000} />}
      </Field>
      <FormMessage>{message ?? fields.days}</FormMessage>
      <div className={confirm.actions}>
        <button type="submit" className={`${button.button} ${button.primary}`} disabled={sending}>
          {sending ? "Aplicando..." : "Confirmar"}
        </button>
        <button type="button" className={`${button.button} ${button.quiet}`} onClick={onClose} disabled={sending}>
          Cancelar
        </button>
      </div>
    </form>
  );
}

function History({ entries }: { entries: ModerationEntry[] }) {
  if (entries.length === 0) {
    return <p className={styles.empty}>Nenhuma ação registrada ainda.</p>;
  }
  return (
    <ol className={styles.history} aria-label="Histórico de moderação">
      {entries.map((entry) => (
        <li key={entry.id}>
          <p>
            <b>{MODERATION_ACTIONS[entry.action] ?? entry.action}</b> {REPORT_TARGETS[entry.targetType]?.toLowerCase()}
            {entry.note && <span className={styles.note}> · {entry.note}</span>}
          </p>
          <small>
            {entry.moderator ? `@${entry.moderator}` : "Automático"} · {formatDate(entry.at)}
          </small>
        </li>
      ))}
    </ol>
  );
}

const SETTING_HINTS: Record<string, string> = {
  labs: "Desligar encerra na hora os laboratórios ao vivo e impede abrir novos. Os replays continuam.",
  registration: "Desligado, ninguém cria conta nova. Quem já tem conta continua entrando.",
  videos: "Desligado, ninguém envia vídeo novo. Os vídeos publicados continuam.",
  review_media: "Ligado, toda imagem e todo vídeo novo só aparece depois de aprovado na aba Imagens e vídeos.",
};

function Switches({ settings, onDone }: { settings: SiteSetting[]; onDone: (text: string) => void }) {
  const [busy, setBusy] = useState<string | null>(null);
  const [error, setError] = useState("");

  async function change(setting: SiteSetting) {
    setBusy(setting.key);
    setError("");
    try {
      await apiSend("PUT", `/api/mod/settings/${setting.key}`, { enabled: !setting.enabled });
      onDone(`${setting.label}: ${setting.enabled ? "desligado" : "ligado"}`);
    } catch (failure) {
      setError(failure instanceof ApiError ? failure.message : "Não foi possível mudar agora.");
    } finally {
      setBusy(null);
    }
  }

  return (
    <section className={styles.switches} aria-labelledby="interruptores">
      <h2 id="interruptores">Interruptores do site</h2>
      <ul>
        {settings.map((setting) => (
          <li key={setting.key}>
            <div>
              <strong>{setting.label}</strong>
              <small>{SETTING_HINTS[setting.key]}</small>
              {setting.changedAt && (
                <small>
                  {setting.enabled ? "Ligado" : "Desligado"} em {formatDate(setting.changedAt)}
                  {setting.changedBy ? ` por @${setting.changedBy.username}` : ""}
                </small>
              )}
            </div>
            <button
              type="button"
              role="switch"
              aria-checked={setting.enabled}
              aria-label={setting.label}
              className={styles.switch}
              onClick={() => change(setting)}
              disabled={busy === setting.key}
            >
              <span>{setting.enabled ? "Ligado" : "Desligado"}</span>
            </button>
          </li>
        ))}
      </ul>
      <p role="alert" className={form.message}>
        {error}
      </p>
    </section>
  );
}

function Team({ members, settings, onDone }: { members: TeamMember[]; settings: SiteSetting[]; onDone: (text: string) => void }) {
  const [busy, setBusy] = useState<string | null>(null);
  const [error, setError] = useState("");
  const [formKey, setFormKey] = useState(0);
  const { formRef, onSubmit, onChange, pending, message, fields } = useSubmit(async (data) => {
    const username = String(data.get("username") ?? "").trim().replace(/^@/, "");
    if (!username) {
      throw new ApiError(400, "Informe o @ da pessoa", { username: "Informe o @ da pessoa" });
    }
    await apiSend("PUT", `/api/mod/team/${encodeURIComponent(username)}`, { role: "moderator" });
    setFormKey((key) => key + 1);
    onDone(`@${username} agora faz parte da moderação`);
  });

  async function remove(member: TeamMember) {
    setBusy(member.person.username);
    setError("");
    try {
      await apiSend("PUT", `/api/mod/team/${encodeURIComponent(member.person.username)}`, { role: "user" });
      onDone(`@${member.person.username} saiu da moderação`);
    } catch (failure) {
      setError(failure instanceof ApiError ? failure.message : "Não foi possível mudar agora.");
    } finally {
      setBusy(null);
    }
  }

  return (
    <div className={styles.team}>
      {settings.length > 0 && <Switches settings={settings} onDone={onDone} />}
      <ul aria-label="Equipe de moderação">
        {members.map((member) => (
          <li key={member.person.id}>
            <Link href={`/u/${member.person.username}`} className={styles.author}>
              <Avatar name={member.person.displayName} src={member.person.avatar} />
              <span>
                {member.person.displayName} <small>@{member.person.username}</small>
              </span>
            </Link>
            {member.role === "admin" ? (
              <span className={styles.role}>Administração</span>
            ) : (
              <button
                type="button"
                className={`${button.button} ${button.plain} ${button.small}`}
                onClick={() => remove(member)}
                disabled={busy === member.person.username}
              >
                Tirar da moderação
              </button>
            )}
          </li>
        ))}
      </ul>
      <p role="alert" className={form.message}>
        {error}
      </p>
      <form key={formKey} ref={formRef} onSubmit={onSubmit} onChange={onChange} noValidate className={styles.form}>
        <Field label="Adicionar à moderação" hint="O @ de quem vai ajudar a moderar. A pessoa passa a ver a fila e o histórico." error={fields.username}>
          {(control) => <input {...control} name="username" autoComplete="off" spellCheck={false} placeholder="@username" />}
        </Field>
        <FormMessage>{fields.role ?? message}</FormMessage>
        <div>
          <button type="submit" className={`${button.button} ${button.primary}`} disabled={pending}>
            {pending ? "Adicionando..." : "Adicionar"}
          </button>
        </div>
      </form>
    </div>
  );
}
