"use client";

import { useEffect, useMemo, useRef, useState, type ReactNode } from "react";
import * as Y from "yjs";
import { apiSend } from "@/lib/api-client";
import { ApiError } from "@/lib/api-error";
import { loadEvents } from "@/lib/lab-events";
import { toBase64, type LabRecord } from "@/lib/lab-protocol";
import { clock, timeline } from "@/lib/lab-replay";
import { chatSnapshot } from "@/lib/lab-chat";
import { revertUpdate } from "@/lib/lab-revert";
import { useLabPeople } from "@/lib/use-lab-people";
import type { Author, Lab } from "@/lib/types";
import sheet from "./answers-sheet.module.css";
import { Avatar } from "./avatar";
import button from "./button.module.css";
import { ConfirmDialog } from "./confirm-dialog";
import { Icon } from "./icons";
import { LabChat } from "./lab-chat";
import styles from "./lab-moderation.module.css";

function Sheet({ open, title, subtitle, className, onClose, children }: { open: boolean; title: string; subtitle: string; className?: string; onClose: () => void; children: ReactNode }) {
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
      className={`${sheet.sheet} ${className ?? ""}`}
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
            <p>{subtitle}</p>
          </div>
          <button type="button" className={sheet.close} onClick={onClose} aria-label={`Fechar: ${title}`}>
            <Icon name="close" />
          </button>
        </header>
        {open && children}
      </div>
    </dialog>
  );
}

type Loaded = { status: "loading" } | { status: "error" } | { status: "ready"; records: LabRecord[] };

export function RevertSheet({ lab, open, onClose, onDone }: { lab: Lab; open: boolean; onClose: () => void; onDone: (text: string) => void }) {
  return (
    <Sheet
      open={open}
      title="Voltar a conversa"
      subtitle="Escolha um ponto. Tudo o que veio depois sai da conversa, mas continua no replay."
      className={styles.revert}
      onClose={onClose}
    >
      <RevertBody lab={lab} onDone={onDone} />
    </Sheet>
  );
}

function RevertBody({ lab, onDone }: { lab: Lab; onDone: (text: string) => void }) {
  const [loaded, setLoaded] = useState<Loaded>({ status: "loading" });

  useEffect(() => {
    let active = true;
    loadEvents(lab.id).then(
      (records) => active && setLoaded({ status: "ready", records }),
      () => active && setLoaded({ status: "error" }),
    );
    return () => {
      active = false;
    };
  }, [lab.id]);

  if (loaded.status === "loading") {
    return (
      <p className={styles.state} aria-busy="true">
        Carregando a conversa...
      </p>
    );
  }
  if (loaded.status === "error") {
    return (
      <p className={styles.state} role="alert">
        Não foi possível carregar a conversa. Tente de novo em instantes.
      </p>
    );
  }
  if (loaded.records.length === 0) {
    return <p className={styles.state}>A conversa ainda está vazia. Não há nada para voltar.</p>;
  }
  return <RevertPicker lab={lab} records={loaded.records} onDone={onDone} />;
}

function RevertPicker({ lab, records, onDone }: { lab: Lab; records: LabRecord[]; onDone: (text: string) => void }) {
  const people = useLabPeople(lab);
  const line = useMemo(() => timeline(records.map((record) => record.at)), [records]);
  const [keep, setKeep] = useState(Math.max(0, records.length - 1));
  const [board, setBoard] = useState(() => ({ doc: new Y.Doc(), applied: 0 }));
  const [state, setState] = useState<{ pending: boolean; error?: string }>({ pending: false });
  const applied = useRef(board);

  useEffect(() => {
    let current = applied.current;
    if (keep < current.applied) {
      current.doc.destroy();
      current = { doc: new Y.Doc(), applied: 0 };
    }
    if (keep > current.applied) {
      const { doc } = current;
      Y.transact(doc, () => records.slice(current.applied, keep).forEach((record) => Y.applyUpdate(doc, record.payload)));
      current = { doc, applied: keep };
    }
    if (current !== applied.current) {
      applied.current = current;
      setBoard(current);
    }
  }, [keep, records]);

  async function revert() {
    const update = revertUpdate(
      records.map((record) => record.payload),
      keep,
    );
    if (!update) {
      setState({ pending: false, error: "Nesse ponto a conversa já está como agora." });
      return;
    }
    setState({ pending: true });
    try {
      await apiSend("POST", `/api/labs/${lab.id}/revert`, { seq: records[keep - 1]?.seq ?? 0, update: toBase64(update) });
      onDone("A conversa voltou ao ponto escolhido.");
    } catch (error) {
      setState({ pending: false, error: error instanceof ApiError ? error.message : "Não foi possível voltar a conversa." });
    }
  }

  const moment = keep === 0 ? 0 : (line.times[keep - 1] ?? 0);

  return (
    <>
      <div className={styles.preview}>
        <LabChat
          chat={chatSnapshot(board.doc)}
          people={people}
          hostId={lab.host.id}
          me={null}
          label="Conversa no ponto escolhido"
          empty="Conversa vazia neste ponto."
        />
      </div>
      <div className={styles.controls}>
        <input
          type="range"
          min={0}
          max={records.length}
          step={1}
          value={keep}
          onChange={(event) => setKeep(Number(event.target.value))}
          aria-label="Ponto da conversa"
          aria-valuetext={keep === 0 ? "Conversa vazia" : `${keep} de ${records.length} mudanças, ${clock(moment)}`}
        />
        <p className={styles.point}>
          <span>{keep === 0 ? "Conversa vazia" : `Mudança ${keep} de ${records.length}`}</span>
          <span>
            {clock(moment)} / {clock(line.duration)}
          </span>
        </p>
        <p role="alert" className={styles.message}>
          {state.error}
        </p>
        <button
          type="button"
          className={`${button.button} ${button.primary} ${button.wide}`}
          onClick={revert}
          disabled={state.pending || keep === records.length}
        >
          {state.pending ? "Voltando..." : "Voltar a conversa para cá"}
        </button>
      </div>
    </>
  );
}

type PeopleProps = { lab: Lab; people: Author[]; me: string; open: boolean; onClose: () => void; onDone: (text: string) => void };

export function PeopleSheet({ lab, people, me, open, onClose, onDone }: PeopleProps) {
  const [removing, setRemoving] = useState<Author | null>(null);
  const others = people.filter((person) => person.id !== me && person.id !== lab.host.id);

  async function remove(person: Author): Promise<string | null> {
    try {
      await apiSend("POST", `/api/labs/${lab.id}/kick`, { userId: person.id });
      setRemoving(null);
      onDone(`${person.displayName} foi removido do laboratório.`);
      return null;
    } catch (error) {
      return error instanceof ApiError ? error.message : "Não foi possível remover agora.";
    }
  }

  return (
    <>
      <Sheet open={open} title="Pessoas na conversa" subtitle="Quem for removido não volta para este laboratório." onClose={onClose}>
        <div className={sheet.body}>
          {others.length === 0 ? (
            <p className={styles.state}>Ninguém além de você está conversando agora.</p>
          ) : (
            <ul className={styles.people} aria-label="Pessoas conversando">
              {others.map((person) => (
                <li key={person.id}>
                  <span className={styles.person}>
                    <Avatar name={person.displayName} src={person.avatar} />
                    <span>
                      {person.displayName}
                      <small>@{person.username}</small>
                    </span>
                  </span>
                  <button
                    type="button"
                    className={`${button.button} ${button.quiet} ${button.small}`}
                    onClick={() => setRemoving(person)}
                    aria-label={`Remover ${person.displayName}`}
                  >
                    Remover
                  </button>
                </li>
              ))}
            </ul>
          )}
        </div>
      </Sheet>
      <ConfirmDialog
        open={removing !== null}
        title={`Remover ${removing?.displayName ?? ""}?`}
        text="A pessoa sai na hora e não consegue voltar para este laboratório. As mensagens dela continuam na conversa; apague-as ou use Voltar a conversa se precisar."
        confirmLabel="Remover"
        pendingLabel="Removendo..."
        onConfirm={() => (removing ? remove(removing) : Promise.resolve(null))}
        onClose={() => setRemoving(null)}
      />
    </>
  );
}
