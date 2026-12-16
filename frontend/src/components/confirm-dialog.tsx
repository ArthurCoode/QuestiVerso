"use client";

import { useEffect, useId, useRef, useState } from "react";
import button from "./button.module.css";
import styles from "./confirm-dialog.module.css";

type Props = {
  open: boolean;
  title: string;
  text: string;
  confirmLabel: string;
  pendingLabel?: string;
  onConfirm: () => Promise<string | null>;
  onClose: () => void;
};

export function ConfirmDialog({ open, title, text, confirmLabel, pendingLabel = "Apagando...", onConfirm, onClose }: Props) {
  const id = useId();
  const dialogRef = useRef<HTMLDialogElement>(null);
  const cancelRef = useRef<HTMLButtonElement>(null);
  const [state, setState] = useState<{ pending: boolean; error?: string }>({ pending: false });

  useEffect(() => {
    const dialog = dialogRef.current;
    if (open && dialog && !dialog.open) {
      dialog.showModal();
      cancelRef.current?.focus();
    } else if (!open && dialog?.open) {
      dialog.close();
    }
  }, [open]);

  function cancel() {
    if (!state.pending) {
      setState({ pending: false });
      onClose();
    }
  }

  async function confirm() {
    setState({ pending: true });
    const error = await onConfirm();
    setState({ pending: false, error: error ?? undefined });
  }

  return (
    <dialog
      ref={dialogRef}
      className={styles.confirm}
      role="alertdialog"
      aria-labelledby={`${id}-titulo`}
      aria-describedby={`${id}-texto`}
      onCancel={(event) => {
        event.preventDefault();
        cancel();
      }}
    >
      <h2 id={`${id}-titulo`}>{title}</h2>
      <p id={`${id}-texto`}>{text}</p>
      <p role="alert" className={styles.error}>
        {state.error}
      </p>
      <div className={styles.actions}>
        <button type="button" className={`${button.button} ${styles.danger}`} onClick={confirm} disabled={state.pending}>
          {state.pending ? pendingLabel : confirmLabel}
        </button>
        <button ref={cancelRef} type="button" className={`${button.button} ${button.quiet}`} onClick={cancel} disabled={state.pending}>
          Cancelar
        </button>
      </div>
    </dialog>
  );
}
