"use client";

import Link from "next/link";
import { Fragment, useCallback, useEffect, useState, type ReactNode } from "react";
import { apiSend } from "@/lib/api-client";
import { ApiError } from "@/lib/api-error";
import { forgetDeck, loadDeck } from "@/lib/deck-store";
import { FACTS } from "@/lib/facts";
import { breakAfter } from "@/lib/feed-breaks";
import { shareLink } from "@/lib/share";
import type { Area, Contribution, DepthLevel, FeedItem, FeedTab, Lab, Page, QuestSummary, Reason, ReportSubject, WeeklyAnswer } from "@/lib/types";
import { usePaged } from "@/lib/use-paged";
import { AnswersSheet, type SheetState } from "./answers-sheet";
import button from "./button.module.css";
import { ConfirmDialog } from "./confirm-dialog";
import { FactBreak, LabBreak } from "./feed-break";
import { LabSheet } from "./lab-sheet";
import { QuestCard, type CardQuest } from "./quest-card";
import { ReplayBreak } from "./replay-break";
import { WeeklyCard } from "./rituals";
import { ReportDialog } from "./report-dialog";
import styles from "./timeline.module.css";
import { WormholeSheet } from "./wormhole-sheet";

export type Entry = { quest: CardQuest; top?: Partial<Record<DepthLevel, Contribution | null>>; reason?: Reason | null };

export type Source = { kind: "feed"; tab: FeedTab } | { kind: "author"; username: string };

export type Breaks = { seed: number; labs: Lab[]; replays: Lab[]; areas: Area[]; weekly?: WeeklyAnswer | null };

const WEEKLY_AFTER = 1;

type Props = { source: Source; firstPage: Page<Entry>; userId: string | null; notice?: string; empty?: ReactNode; breaks?: Breaks };

function BreakAt({ position, breaks }: { position: number; breaks: Breaks }) {
  if (position === WEEKLY_AFTER && breaks.weekly) {
    return <WeeklyCard weekly={breaks.weekly} />;
  }
  const found = breakAfter(position, breaks.seed, FACTS.length, breaks.labs.length, breaks.replays.length);
  if (!found) {
    return null;
  }
  if (found.kind === "lab") {
    const lab = breaks.labs[found.index];
    return lab ? <LabBreak lab={lab} /> : null;
  }
  if (found.kind === "replay") {
    const replay = breaks.replays[found.index];
    return replay ? <ReplayBreak lab={replay} /> : null;
  }
  const fact = FACTS[found.index];
  return fact ? <FactBreak fact={fact} area={breaks.areas.find((area) => area.slug === fact.area)} /> : null;
}

function pathOf(source: Source, cursor: string): string {
  const after = encodeURIComponent(cursor);
  return source.kind === "feed" ? `/api/feed?tab=${source.tab}&cursor=${after}` : `/api/quests?author=${encodeURIComponent(source.username)}&cursor=${after}`;
}

function adapterOf(source: Source) {
  return (page: Page<FeedItem | QuestSummary>): Page<Entry> => ({
    nextCursor: page.nextCursor,
    items: page.items.map((item) => {
      if (source.kind === "feed") {
        const feedItem = item as FeedItem;
        return { quest: feedItem.quest, top: feedItem.top, reason: feedItem.reason };
      }
      return { quest: item as QuestSummary };
    }),
  });
}

export function Timeline({ source, firstPage, userId, notice, empty, breaks }: Props) {
  const { page, setPage, loading, error, loadMore, sentinelRef } = usePaged<Entry, FeedItem | QuestSummary>(
    firstPage,
    (cursor) => pathOf(source, cursor),
    (entry) => entry.quest.id,
    adapterOf(source),
  );
  const [answering, setAnswering] = useState<{ quest: CardQuest; sheet: SheetState } | null>(null);
  const [wormholes, setWormholes] = useState<QuestSummary | null>(null);
  const [labs, setLabs] = useState<QuestSummary | null>(null);
  const [reporting, setReporting] = useState<ReportSubject | null>(null);
  const [deleting, setDeleting] = useState<QuestSummary | null>(null);
  const [toast, setToast] = useState<{ text: string; key: number } | undefined>(notice ? { text: notice, key: 0 } : undefined);

  useEffect(() => {
    if (notice) {
      window.history.replaceState(null, "", window.location.pathname);
    }
  }, [notice]);

  const say = useCallback((text: string) => setToast({ text, key: Date.now() }), []);

  useEffect(() => {
    if (!toast) {
      return;
    }
    const timer = setTimeout(() => setToast(undefined), 2200);
    return () => clearTimeout(timer);
  }, [toast]);

  async function share(quest: QuestSummary) {
    const result = await shareLink(quest.title, `/quest/${quest.id}`);
    if (result === "copied") {
      say("Link copiado");
    } else if (result === "failed") {
      say("Não conseguimos copiar o link");
    }
  }

  async function deleteQuest(quest: QuestSummary): Promise<string | null> {
    try {
      await apiSend("DELETE", `/api/quests/${quest.id}`);
    } catch (failure) {
      return failure instanceof ApiError ? failure.message : "Não foi possível apagar a quest.";
    }
    forgetDeck(quest.id);
    setDeleting(null);
    setPage((current) => ({ ...current, items: current.items.filter((entry) => entry.quest.id !== quest.id) }));
    say("Quest apagada");
    return null;
  }

  if (page.items.length === 0 && empty) {
    return (
      <>
        {empty}
        <p className={styles.toast} role="status" data-on={toast ? "" : undefined}>
          {toast?.text}
        </p>
      </>
    );
  }

  return (
    <div className={styles.timeline}>
      {page.items.map((entry, position) => (
        <Fragment key={entry.quest.id}>
          <QuestCard
            eager={position === 0}
            quest={entry.quest}
            top={entry.top}
            reason={entry.reason}
            userId={userId}
            onAnswers={(level) => setAnswering({ quest: entry.quest, sheet: { level, compose: false } })}
            onWormholes={() => setWormholes(entry.quest)}
            onLabs={() => setLabs(entry.quest)}
            onShare={() => share(entry.quest)}
            onDelete={() => setDeleting(entry.quest)}
            onReport={setReporting}
            onError={say}
          />
          {breaks && <BreakAt position={position} breaks={breaks} />}
        </Fragment>
      ))}

      <div ref={sentinelRef} className={styles.end}>
        {page.nextCursor ? (
          error ? (
            <>
              <p>{error}</p>
              <button type="button" className={`${button.button} ${button.quiet}`} onClick={loadMore}>
                Tentar de novo
              </button>
            </>
          ) : (
            <p aria-busy={loading}>Carregando mais quests...</p>
          )
        ) : (
          source.kind === "feed" && (
            <>
              <h2>Você chegou ao fim.</h2>
              <p>Toda grande pergunta começou com alguém que não achou a resposta. Que tal a sua?</p>
              <Link href="/nova" className={`${button.button} ${button.primary}`}>
                Criar quest
              </Link>
            </>
          )
        )}
      </div>

      {answering && (
        <AnswersSheet
          quest={answering.quest}
          state={answering.sheet}
          userId={userId}
          onChange={(sheet) => setAnswering(sheet ? { quest: answering.quest, sheet } : null)}
          onChanged={() => loadDeck(answering.quest.id, true)}
          onReport={setReporting}
        />
      )}

      <WormholeSheet quest={wormholes} userId={userId} onClose={() => setWormholes(null)} />

      <LabSheet quest={labs} userId={userId} onClose={() => setLabs(null)} />

      <ReportDialog subject={reporting} onClose={() => setReporting(null)} />

      <ConfirmDialog
        open={deleting !== null}
        title="Apagar esta quest?"
        text="Ela sai do feed junto com as respostas. Você não poderá desfazer."
        confirmLabel="Apagar quest"
        onConfirm={() => (deleting ? deleteQuest(deleting) : Promise.resolve(null))}
        onClose={() => setDeleting(null)}
      />

      <p className={styles.toast} role="status" data-on={toast ? "" : undefined}>
        {toast?.text}
      </p>
    </div>
  );
}
