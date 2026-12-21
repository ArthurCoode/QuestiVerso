"use client";

import Link from "next/link";
import { useEffect, useRef, useState } from "react";
import { apiSend } from "@/lib/api-client";
import { ApiError } from "@/lib/api-error";
import { useDeck } from "@/lib/deck-store";
import { loginPath } from "@/lib/params";
import { DEPTH_LEVELS, type Contribution, type DepthLevel, type QuestSummary, type ReportSubject } from "@/lib/types";
import { LEVELS } from "@/lib/vocabulary";
import styles from "./answers-sheet.module.css";
import button from "./button.module.css";
import { ConfirmDialog } from "./confirm-dialog";
import { ContributionComposer } from "./contribution-composer";
import { ContributionList } from "./contribution-list";
import { Icon } from "./icons";

export type SheetState = { level: DepthLevel; compose: boolean; editing?: Contribution };

type Props = {
  quest: QuestSummary;
  state: SheetState | null;
  userId: string | null;
  onChange: (state: SheetState | null) => void;
  onChanged: () => void;
  onReport: (subject: ReportSubject) => void;
};

type Notice = { level: DepthLevel; text: string; version: number };

export function AnswersSheet({ quest, state, userId, onChange, onChanged, onReport }: Props) {
  const dialogRef = useRef<HTMLDialogElement>(null);
  const levelsRef = useRef<HTMLDivElement>(null);
  const [shown, setShown] = useState(state);
  if (state && state !== shown) {
    setShown(state);
  }
  const [notice, setNotice] = useState<Notice>();
  const [deleting, setDeleting] = useState<Contribution | null>(null);
  const deck = useDeck(quest.id, state !== null);
  const counts = deck?.status === "ready" ? deck.deck.quest.contributionCounts : undefined;
  const open = state !== null;

  useEffect(() => {
    const dialog = dialogRef.current;
    if (!dialog) {
      return;
    }
    if (open && !dialog.open) {
      dialog.showModal();
    } else if (!open && dialog.open) {
      dialog.close();
    }
  }, [open]);

  const level = shown?.level ?? "surface";
  const writing = Boolean(shown?.compose || shown?.editing);

  useEffect(() => {
    const row = levelsRef.current;
    const chip = row?.querySelector<HTMLElement>('[aria-pressed="true"]');
    if (row && chip) {
      row.scrollLeft = chip.offsetLeft - (row.clientWidth - chip.offsetWidth) / 2;
    }
  }, [level, open, counts]);

  const close = () => onChange(null);

  function announce(target: DepthLevel, text: string) {
    setNotice({ level: target, text, version: (notice?.version ?? 0) + 1 });
    onChanged();
    onChange({ level: target, compose: false });
  }

  async function deleteContribution(target: Contribution): Promise<string | null> {
    try {
      await apiSend("DELETE", `/api/contributions/${target.id}`);
    } catch (error) {
      return error instanceof ApiError ? error.message : "Não foi possível apagar a resposta.";
    }
    setDeleting(null);
    announce(target.depthLevel, "Resposta apagada.");
    return null;
  }

  return (
    <>
      <dialog
        ref={dialogRef}
        className={styles.sheet}
        aria-labelledby="respostas-titulo"
        onCancel={(event) => {
          event.preventDefault();
          close();
        }}
        onClick={(event) => {
          if (event.target === event.currentTarget) {
            close();
          }
        }}
      >
        {shown && (
          <div className={styles.inner}>
            <header className={styles.header}>
              <div>
                <h2 id="respostas-titulo">Respostas</h2>
                <p>{quest.title}</p>
              </div>
              <button type="button" className={styles.close} onClick={close} aria-label="Fechar respostas">
                <Icon name="close" />
              </button>
            </header>

            <div ref={levelsRef} className={styles.levels} role="group" aria-label="Níveis das respostas">
              {DEPTH_LEVELS.map((option) => (
                <button
                  key={option}
                  type="button"
                  className={styles.chip}
                  aria-pressed={option === level}
                  onClick={() => onChange({ level: option, compose: false })}
                >
                  {LEVELS[option].name}
                  {counts && <span>{counts[option]}</span>}
                </button>
              ))}
            </div>

            <div className={styles.body}>
              {writing && userId ? (
                <ContributionComposer
                  key={shown.editing?.id ?? level}
                  questId={quest.id}
                  level={level}
                  editing={shown.editing}
                  onCancel={() => onChange({ level, compose: false })}
                  onSaved={(target) => announce(target, shown.editing ? "Resposta atualizada." : "Resposta publicada.")}
                />
              ) : (
                <>
                  <p className={styles.description}>{LEVELS[level].description}</p>
                  <ContributionList
                    key={`${level}:${notice?.version ?? 0}`}
                    questId={quest.id}
                    level={level}
                    userId={userId}
                    onEdit={(contribution) => {
                      setNotice(undefined);
                      onChange({ level, compose: false, editing: contribution });
                    }}
                    onDelete={setDeleting}
                    onReport={(contribution) =>
                      onReport({ type: "contribution", id: contribution.id, label: `Resposta de ${contribution.author.displayName}` })
                    }
                  />
                </>
              )}
            </div>

            {!writing && (
              <footer className={styles.footer}>
                <p role="status" className={styles.status}>
                  {notice?.level === level ? notice.text : ""}
                </p>
                {userId ? (
                  <button
                    type="button"
                    className={`${button.button} ${button.primary} ${button.wide}`}
                    onClick={() => {
                      setNotice(undefined);
                      onChange({ level, compose: true });
                    }}
                  >
                    Responder {LEVELS[level].in}
                  </button>
                ) : (
                  <Link href={loginPath(`/quest/${quest.id}?nivel=${level}`)} className={`${button.button} ${button.primary} ${button.wide}`}>
                    Entrar para responder
                  </Link>
                )}
              </footer>
            )}
          </div>
        )}
      </dialog>

      <ConfirmDialog
        open={deleting !== null}
        title="Apagar esta resposta?"
        text="Ela sai da quest e perde as reações. Você não poderá desfazer."
        confirmLabel="Apagar resposta"
        onConfirm={() => (deleting ? deleteContribution(deleting) : Promise.resolve(null))}
        onClose={() => setDeleting(null)}
      />
    </>
  );
}
