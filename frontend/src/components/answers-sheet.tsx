"use client";

import Link from "next/link";
import { useEffect, useRef, useState } from "react";
import { useDeck } from "@/lib/deck-store";
import { loginPath } from "@/lib/params";
import { DEPTH_LEVELS, type DepthLevel, type QuestSummary } from "@/lib/types";
import { LEVELS } from "@/lib/vocabulary";
import styles from "./answers-sheet.module.css";
import button from "./button.module.css";
import { ContributionComposer } from "./contribution-composer";
import { ContributionList } from "./contribution-list";
import { Icon } from "./icons";

export type SheetState = { level: DepthLevel; compose: boolean };

type Props = {
  quest: QuestSummary;
  state: SheetState | null;
  userId: string | null;
  onChange: (state: SheetState | null) => void;
  onPublished: (level: DepthLevel) => void;
};

export function AnswersSheet({ quest, state, userId, onChange, onPublished }: Props) {
  const dialogRef = useRef<HTMLDialogElement>(null);
  const levelsRef = useRef<HTMLDivElement>(null);
  const [shown, setShown] = useState(state);
  if (state && state !== shown) {
    setShown(state);
  }
  const [published, setPublished] = useState<{ level: DepthLevel; version: number }>();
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

  useEffect(() => {
    const row = levelsRef.current;
    const chip = row?.querySelector<HTMLElement>('[aria-pressed="true"]');
    if (row && chip) {
      row.scrollLeft = chip.offsetLeft - (row.clientWidth - chip.offsetWidth) / 2;
    }
  }, [level, open, counts]);
  const close = () => onChange(null);

  return (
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
            {shown.compose && userId ? (
              <ContributionComposer
                key={level}
                questId={quest.id}
                level={level}
                onCancel={() => onChange({ level, compose: false })}
                onPublished={(target) => {
                  setPublished({ level: target, version: (published?.version ?? 0) + 1 });
                  onPublished(target);
                  onChange({ level: target, compose: false });
                }}
              />
            ) : (
              <>
                <p className={styles.description}>{LEVELS[level].description}</p>
                <ContributionList key={`${level}:${published?.version ?? 0}`} questId={quest.id} level={level} userId={userId} />
              </>
            )}
          </div>

          {!shown.compose && (
            <footer className={styles.footer}>
              <p role="status" className={styles.status}>
                {published?.level === level ? "Resposta publicada." : ""}
              </p>
              {userId ? (
                <button
                  type="button"
                  className={`${button.button} ${button.primary} ${button.wide}`}
                  onClick={() => onChange({ level, compose: true })}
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
  );
}
