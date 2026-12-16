"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useCallback, useEffect, useRef, useState } from "react";
import { apiGet, apiSend } from "@/lib/api-client";
import { ApiError } from "@/lib/api-error";
import { forgetDeck, loadDeck, seedDeck } from "@/lib/deck-store";
import { SLIDES, shouldLoadMore, snapIndex } from "@/lib/feed";
import { shareLink } from "@/lib/share";
import type { Deck, FeedPage, FeedTab, Page, QuestSummary, Reason, ReportSubject } from "@/lib/types";
import { AnswersSheet, type SheetState } from "./answers-sheet";
import button from "./button.module.css";
import { ConfirmDialog } from "./confirm-dialog";
import { LabSheet } from "./lab-sheet";
import { ReportDialog } from "./report-dialog";
import { WormholeSheet } from "./wormhole-sheet";
import { Icon } from "./icons";
import styles from "./quest-feed.module.css";
import { QuestPost } from "./quest-post";

type Props = {
  firstPage: Page<QuestSummary>;
  userId: string | null;
  initialDecks?: Record<string, Deck>;
  single?: { initialSlide: number };
  notice?: string;
  feed?: { tab: FeedTab; reasons: Record<string, Reason | null> };
};

async function nextFeedPage(
  tab: FeedTab,
  cursor: string,
  setReasons: (update: (known: Record<string, Reason | null>) => Record<string, Reason | null>) => void,
): Promise<Page<QuestSummary>> {
  const page = await apiGet<FeedPage>(`/api/feed?tab=${tab}&cursor=${encodeURIComponent(cursor)}`);
  page.items.forEach((item) => seedDeck({ quest: item.quest, top: item.top }));
  setReasons((known) => ({ ...known, ...Object.fromEntries(page.items.map((item) => [item.quest.id, item.reason])) }));
  return { items: page.items.map((item) => item.quest), nextCursor: page.nextCursor };
}

const TYPING = "input, textarea, select, [contenteditable='true']";

function stillMotion(): ScrollBehavior {
  return window.matchMedia("(prefers-reduced-motion: reduce)").matches ? "auto" : "smooth";
}

export function QuestFeed({ firstPage, userId, initialDecks, single, notice, feed }: Props) {
  const router = useRouter();
  const feedRef = useRef<HTMLDivElement>(null);
  const [items, setItems] = useState(firstPage.items);
  const [cursor, setCursor] = useState(firstPage.nextCursor);
  const [loading, setLoading] = useState<{ busy: boolean; error?: string }>({ busy: false });
  const [current, setCurrent] = useState(0);
  const [sheet, setSheet] = useState<SheetState | null>(null);
  const [toast, setToast] = useState<{ text: string; key: number } | undefined>(notice ? { text: notice, key: 0 } : undefined);
  const [deleting, setDeleting] = useState<QuestSummary | null>(null);
  const [wormholes, setWormholes] = useState<QuestSummary | null>(null);
  const [labs, setLabs] = useState<QuestSummary | null>(null);
  const [reporting, setReporting] = useState<ReportSubject | null>(null);
  const [reasons, setReasons] = useState(feed?.reasons ?? {});

  useEffect(() => {
    if (notice) {
      window.history.replaceState(null, "", window.location.pathname);
    }
  }, [notice]);

  const quest = items[current] ?? items[0];

  const loadMore = useCallback(async () => {
    if (!cursor || loading.busy) {
      return;
    }
    setLoading({ busy: true });
    try {
      const next = feed
        ? await nextFeedPage(feed.tab, cursor, setReasons)
        : await apiGet<Page<QuestSummary>>(`/api/quests?cursor=${encodeURIComponent(cursor)}`);
      setItems((known) => {
        const ids = new Set(known.map((item) => item.id));
        return [...known, ...next.items.filter((item) => !ids.has(item.id))];
      });
      setCursor(next.nextCursor);
      setLoading({ busy: false });
    } catch (error) {
      setLoading({ busy: false, error: error instanceof ApiError ? error.message : "Não foi possível carregar mais quests." });
    }
  }, [cursor, loading.busy, feed]);

  const say = useCallback((text: string) => setToast({ text, key: Date.now() }), []);

  useEffect(() => {
    if (!toast) {
      return;
    }
    const timer = setTimeout(() => setToast(undefined), 2200);
    return () => clearTimeout(timer);
  }, [toast]);

  const step = useCallback((direction: 1 | -1) => {
    const feed = feedRef.current;
    if (feed) {
      feed.scrollBy({ top: direction * feed.clientHeight, behavior: stillMotion() });
    }
  }, []);

  const dive = useCallback((direction: 1 | -1) => {
    const feed = feedRef.current;
    if (!feed) {
      return;
    }
    const index = snapIndex(feed.scrollTop, feed.clientHeight, feed.children.length);
    const track = feed.children[index]?.querySelector<HTMLElement>("[data-track]");
    if (!track) {
      return;
    }
    const slide = snapIndex(track.scrollLeft, track.clientWidth, SLIDES);
    const target = Math.max(0, Math.min(SLIDES - 1, slide + direction));
    track.scrollTo({ left: target * track.clientWidth, behavior: stillMotion() });
  }, []);

  useEffect(() => {
    function onKey(event: KeyboardEvent) {
      if (sheet || event.altKey || event.ctrlKey || event.metaKey || (event.target as Element | null)?.closest?.(TYPING)) {
        return;
      }
      const moves: Record<string, () => void> = {
        ArrowRight: () => dive(1),
        ArrowLeft: () => dive(-1),
        ...(single ? {} : { ArrowDown: () => step(1), ArrowUp: () => step(-1) }),
      };
      const move = moves[event.key];
      if (move) {
        event.preventDefault();
        move();
      }
    }
    window.addEventListener("keydown", onKey);
    return () => window.removeEventListener("keydown", onKey);
  }, [sheet, single, dive, step]);

  function onScroll() {
    const feed = feedRef.current;
    if (!feed || single) {
      return;
    }
    const index = snapIndex(feed.scrollTop, feed.clientHeight, items.length + 1);
    if (index !== current) {
      setCurrent(Math.min(index, items.length - 1));
    }
    if (shouldLoadMore(index, items.length) && !loading.error) {
      loadMore();
    }
  }

  async function share(target: QuestSummary) {
    const result = await shareLink(target.title, `/quest/${target.id}`);
    if (result === "copied") {
      say("Link copiado");
    } else if (result === "failed") {
      say("Não conseguimos copiar o link");
    }
  }

  async function deleteQuest(target: QuestSummary): Promise<string | null> {
    try {
      await apiSend("DELETE", `/api/quests/${target.id}`);
    } catch (error) {
      return error instanceof ApiError ? error.message : "Não foi possível apagar a quest.";
    }
    forgetDeck(target.id);
    setDeleting(null);
    if (single) {
      router.replace("/?aviso=quest-apagada");
    } else {
      setItems((known) => known.filter((item) => item.id !== target.id));
      say("Quest apagada");
    }
    return null;
  }

  return (
    <div className={styles.frame}>
      <div ref={feedRef} className={styles.feed} data-single={single ? "" : undefined} onScroll={onScroll}>
        {items.map((item, index) => (
          <QuestPost
            key={item.id}
            quest={item}
            load={Math.abs(index - current) <= 1}
            near={Math.abs(index - current) <= 2}
            animate={index === current && sheet === null}
            initialDeck={initialDecks?.[item.id]}
            initialSlide={single ? single.initialSlide : 0}
            reason={reasons[item.id] ?? null}
            headingLevel={single ? 1 : 2}
            userId={userId}
            onOpenAnswers={(level, compose) => {
              setCurrent(index);
              setSheet({ level, compose: compose && userId !== null });
            }}
            onShare={() => share(item)}
            onDelete={() => setDeleting(item)}
            onOpenWormholes={() => setWormholes(item)}
            onOpenLabs={() => setLabs(item)}
            onReport={setReporting}
            onError={say}
          />
        ))}
        {!single && (
          <section className={styles.end} aria-label="Fim do feed">
            {cursor || loading.busy ? (
              loading.error ? (
                <>
                  <p>{loading.error}</p>
                  <button
                    type="button"
                    className={`${button.button} ${button.quiet}`}
                    onClick={() => {
                      setLoading({ busy: false });
                      loadMore();
                    }}
                  >
                    Tentar de novo
                  </button>
                </>
              ) : (
                <p aria-busy="true">Carregando mais quests...</p>
              )
            ) : (
              <>
                <h2>Você chegou ao fundo do feed.</h2>
                <p>Toda grande pergunta começou com alguém que não achou a resposta. Que tal a sua?</p>
                <Link href="/nova" className={`${button.button} ${button.primary}`}>
                  Criar quest
                </Link>
              </>
            )}
          </section>
        )}
      </div>

      {!single && (
        <div className={styles.step}>
          <button type="button" aria-label="Quest anterior" onClick={() => step(-1)} disabled={current === 0}>
            <Icon name="up" />
          </button>
          <button type="button" aria-label="Próxima quest" onClick={() => step(1)}>
            <Icon name="down" />
          </button>
        </div>
      )}

      {quest && (
        <AnswersSheet
          quest={quest}
          state={sheet}
          userId={userId}
          onChange={setSheet}
          onChanged={() => loadDeck(quest.id, true)}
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
