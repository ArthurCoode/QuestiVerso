"use client";

import { useRouter } from "next/navigation";
import { useState, type FormEvent } from "react";
import { apiGet, apiSend } from "@/lib/api-client";
import { ApiError } from "@/lib/api-error";
import { formatDate } from "@/lib/format";
import type { MediaReviewItem } from "@/lib/guardian";
import { Avatar } from "./avatar";
import button from "./button.module.css";
import { Field, FormMessage } from "./field";
import form from "./form.module.css";
import styles from "./moderation.module.css";

const BLOCK_REASONS = [
  { value: "minor_safety", label: "Risco a criança ou adolescente" },
  { value: "sexual_content", label: "Conteúdo sexual" },
  { value: "other", label: "Outro motivo grave" },
];

type Decision = "approve" | "reject" | "block";

export function MediaReview({ items, onDone }: { items: MediaReviewItem[]; onDone: (text: string) => void }) {
  const router = useRouter();
  const [busy, setBusy] = useState<string | null>(null);
  const [reason, setReason] = useState("minor_safety");
  const [message, setMessage] = useState("");

  async function decide(item: MediaReviewItem, decision: Decision) {
    setBusy(item.id);
    setMessage("");
    try {
      await apiSend("POST", `/api/mod/media/${item.kind}/${item.id}`, { decision, reason: decision === "block" ? reason : null });
      onDone(decision === "approve" ? "Arquivo aprovado." : decision === "reject" ? "Arquivo recusado e retirado." : "Arquivo bloqueado. Ele não pode mais ser enviado.");
      router.refresh();
    } catch (error) {
      setMessage(error instanceof ApiError ? error.message : "Não foi possível registrar agora.");
    } finally {
      setBusy(null);
    }
  }

  if (items.length === 0) {
    return <p className={styles.empty}>Nenhuma imagem ou vídeo esperando revisão.</p>;
  }

  return (
    <>
      <p className={styles.note}>
        Imagens e vídeos de adolescentes, e de todas as contas quando a revisão de toda mídia está ligada, só aparecem para outras pessoas
        depois de aprovados. Bloquear guarda a impressão digital do
        arquivo e recusa qualquer novo envio igual. Se houver risco a uma criança ou adolescente, siga também o procedimento de denúncia às
        autoridades.
      </p>
      <Field label="Motivo usado ao bloquear">
        {(control) => (
          <select {...control} value={reason} onChange={(event) => setReason(event.currentTarget.value)}>
            {BLOCK_REASONS.map((option) => (
              <option key={option.value} value={option.value}>
                {option.label}
              </option>
            ))}
          </select>
        )}
      </Field>
      <FormMessage>{message}</FormMessage>
      <ul className={styles.list} aria-label="Arquivos esperando revisão">
        {items.map((item) => (
          <li key={item.id}>
            <article className={styles.card} aria-label={`${item.kind === "image" ? "Imagem" : "Vídeo"} de @${item.owner.username}`}>
              <p className={styles.kicker}>
                <span>{item.kind === "image" ? (item.purpose === "avatar" ? "Foto de perfil" : "Imagem") : "Vídeo"}</span>
                <span className={styles.priority}>Adolescente</span>
                <span className={styles.count}>{formatDate(item.createdAt)}</span>
              </p>
              {item.video ? (
                <video className={styles.image} src={item.video} poster={item.preview} controls muted playsInline preload="metadata" aria-label="Vídeo em revisão" />
              ) : (
                // eslint-disable-next-line @next/next/no-img-element
                <img className={styles.image} src={item.preview} alt="Imagem em revisão" loading="lazy" />
              )}
              <p className={styles.author}>
                <Avatar name={item.owner.displayName} src={item.owner.avatar} size="small" />
                <span>
                  {item.owner.displayName} · @{item.owner.username}
                  {item.usedIn && (
                    <>
                      {" · "}
                      <a href={item.usedIn}>ver a quest</a>
                    </>
                  )}
                </span>
              </p>
              <div className={styles.actions}>
                <button type="button" className={`${button.button} ${button.primary} ${button.small}`} disabled={busy !== null} onClick={() => decide(item, "approve")}>
                  Aprovar
                </button>
                <button type="button" className={`${button.button} ${button.quiet} ${button.small}`} disabled={busy !== null} onClick={() => decide(item, "reject")}>
                  Recusar
                </button>
                <button type="button" className={`${button.button} ${button.quiet} ${button.small}`} disabled={busy !== null} onClick={() => decide(item, "block")}>
                  Bloquear o arquivo
                </button>
              </div>
            </article>
          </li>
        ))}
      </ul>
    </>
  );
}

type Row = { section: string; item: string; value: number };

function monthStart(): string {
  const today = new Date();
  return `${today.getFullYear()}-${String(today.getMonth() + 1).padStart(2, "0")}-01`;
}

function todayIso(): string {
  const today = new Date();
  return `${today.getFullYear()}-${String(today.getMonth() + 1).padStart(2, "0")}-${String(today.getDate()).padStart(2, "0")}`;
}

export function Transparency() {
  const [from, setFrom] = useState(monthStart);
  const [to, setTo] = useState(todayIso);
  const [rows, setRows] = useState<Row[] | null>(null);
  const [errors, setErrors] = useState<Record<string, string>>({});
  const [message, setMessage] = useState("");
  const [pending, setPending] = useState(false);
  const query = `from=${encodeURIComponent(from)}&to=${encodeURIComponent(to)}`;

  async function load(event: FormEvent) {
    event.preventDefault();
    setPending(true);
    setErrors({});
    setMessage("");
    try {
      const report = await apiGet<{ rows: Row[] }>(`/api/mod/transparency?${query}`);
      setRows(report.rows);
    } catch (error) {
      if (error instanceof ApiError) {
        setErrors(error.fields);
      }
      setMessage(error instanceof ApiError ? error.message : "Não foi possível gerar agora.");
    } finally {
      setPending(false);
    }
  }

  const sections = rows ? [...new Set(rows.map((row) => row.section))] : [];

  return (
    <div className={form.form}>
      <p className={styles.note}>
        Números do período para o relatório de transparência: denúncias, ações da moderação e proteção de adolescentes. Nenhum dado pessoal
        entra no relatório.
      </p>
      <form className={form.pair} onSubmit={load} noValidate>
        <Field label="De" error={errors.from}>
          {(control) => <input {...control} type="date" value={from} onChange={(event) => setFrom(event.currentTarget.value)} />}
        </Field>
        <Field label="Até" error={errors.to}>
          {(control) => <input {...control} type="date" value={to} onChange={(event) => setTo(event.currentTarget.value)} />}
        </Field>
        <div className={styles.actions}>
          <button type="submit" className={`${button.button} ${button.primary}`} disabled={pending}>
            {pending ? "Gerando..." : "Gerar relatório"}
          </button>
          <a href={`/api/mod/transparency.csv?${query}`} download className={`${button.button} ${button.quiet}`}>
            Baixar CSV
          </a>
        </div>
      </form>
      <FormMessage>{message}</FormMessage>
      {rows &&
        sections.map((section) => (
          <section key={section} aria-label={section}>
            <h2 className={styles.kicker}>{section}</h2>
            <dl className={styles.numbers}>
              {rows
                .filter((row) => row.section === section)
                .map((row) => (
                  <div key={row.item}>
                    <dt>{row.item}</dt>
                    <dd>{row.value}</dd>
                  </div>
                ))}
            </dl>
          </section>
        ))}
    </div>
  );
}
