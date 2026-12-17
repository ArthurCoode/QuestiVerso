"use client";

import { useEffect, useId, useRef, useState } from "react";
import { apiSend } from "@/lib/api-client";
import { REPORT_REASON_VALUES, type ReportReason, type ReportSubject } from "@/lib/types";
import { useSubmit } from "@/lib/use-submit";
import { REPORT_REASONS } from "@/lib/vocabulary";
import button from "./button.module.css";
import confirm from "./confirm-dialog.module.css";
import { Field, FormMessage } from "./field";
import form from "./form.module.css";
import { Icon } from "./icons";
import styles from "./report-dialog.module.css";

const MAX_DETAILS = 1000;

type Props = { subject: ReportSubject | null; onClose: () => void };

export function ReportDialog({ subject, onClose }: Props) {
  const dialogRef = useRef<HTMLDialogElement>(null);
  const [shown, setShown] = useState(subject);
  if (subject && subject !== shown) {
    setShown(subject);
  }
  const open = subject !== null;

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
      className={`${confirm.confirm} ${styles.report}`}
      aria-label="Denunciar"
      onCancel={(event) => {
        event.preventDefault();
        onClose();
      }}
    >
      {shown && open && <ReportForm key={`${shown.type}:${shown.id}`} subject={shown} onClose={onClose} />}
    </dialog>
  );
}

function ReportForm({ subject, onClose }: { subject: ReportSubject; onClose: () => void }) {
  const id = useId();
  const [reason, setReason] = useState<ReportReason | null>(null);
  const [details, setDetails] = useState("");
  const [sent, setSent] = useState(false);
  const { formRef, onSubmit, onChange, pending, message, fields } = useSubmit(async () => {
    await apiSend("POST", "/api/reports", { targetType: subject.type, targetId: subject.id, reason, details });
    setSent(true);
  });

  if (sent) {
    return (
      <div className={styles.done} role="status">
        <Icon name="shield" />
        <h2>Obrigado por avisar</h2>
        <p>A moderação vai analisar. Se precisar, você também pode bloquear quem incomodou, pelo perfil da pessoa.</p>
        <button type="button" className={`${button.button} ${button.primary} ${button.wide}`} onClick={onClose}>
          Fechar
        </button>
      </div>
    );
  }

  return (
    <form ref={formRef} onSubmit={onSubmit} onChange={onChange} noValidate aria-labelledby={`${id}-titulo`}>
      <div>
        <h2 id={`${id}-titulo`}>Denunciar</h2>
        <p className={form.hint}>{subject.label}</p>
      </div>
      <fieldset className={styles.reasons}>
        <legend>O que está errado?</legend>
        {REPORT_REASON_VALUES.map((value) => (
          <label key={value} className={form.option}>
            <input type="radio" name="reason" value={value} checked={reason === value} onChange={() => setReason(value)} />
            <span>
              {REPORT_REASONS[value].name}
              <small>{REPORT_REASONS[value].hint}</small>
            </span>
          </label>
        ))}
      </fieldset>
      {fields.reason && <p className={form.error}>Escolha um motivo.</p>}
      <div className={form.field}>
        <Field label="Detalhes (opcional)" hint={`${details.length}/${MAX_DETAILS}`} error={fields.details}>
          {(control) => (
            <textarea {...control} data-field="details" rows={3} maxLength={MAX_DETAILS} value={details} onChange={(event) => setDetails(event.target.value)} />
          )}
        </Field>
      </div>
      <FormMessage>{message}</FormMessage>
      <div className={confirm.actions}>
        <button type="submit" className={`${button.button} ${button.primary}`} disabled={pending || reason === null}>
          {pending ? "Enviando..." : "Enviar denúncia"}
        </button>
        <button type="button" className={`${button.button} ${button.quiet}`} onClick={onClose} disabled={pending}>
          Cancelar
        </button>
      </div>
    </form>
  );
}
