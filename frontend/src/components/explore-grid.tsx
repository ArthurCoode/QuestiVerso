"use client";

import Link from "next/link";
import { useEffect, useRef, useState } from "react";
import { apiGet } from "@/lib/api-client";
import { ApiError } from "@/lib/api-error";
import type { Area, Page, QuestSummary } from "@/lib/types";
import { TYPES } from "@/lib/vocabulary";
import button from "./button.module.css";
import styles from "./explore-grid.module.css";
import { QuestArt } from "./quest-art";

type Props = { areas: Area[]; area?: string; firstPage: Page<QuestSummary> };

export function ExploreGrid({ areas, area, firstPage }: Props) {
  const sentinelRef = useRef<HTMLDivElement>(null);
  const [page, setPage] = useState(firstPage);
  const [state, setState] = useState<{ loading: boolean; error?: string }>({ loading: false });
  const busy = useRef(false);

  async function loadMore() {
    if (!page.nextCursor || busy.current) {
      return;
    }
    busy.current = true;
    setState({ loading: true });
    try {
      const params = new URLSearchParams({ cursor: page.nextCursor });
      if (area) {
        params.set("area", area);
      }
      const next = await apiGet<Page<QuestSummary>>(`/api/quests?${params}`);
      setPage((current) => {
        const known = new Set(current.items.map((item) => item.id));
        return { items: [...current.items, ...next.items.filter((item) => !known.has(item.id))], nextCursor: next.nextCursor };
      });
      setState({ loading: false });
    } catch (error) {
      setState({ loading: false, error: error instanceof ApiError ? error.message : "Não foi possível carregar mais quests." });
    } finally {
      busy.current = false;
    }
  }

  const loadMoreRef = useRef(loadMore);
  useEffect(() => {
    loadMoreRef.current = loadMore;
  });

  useEffect(() => {
    const sentinel = sentinelRef.current;
    if (!sentinel || state.error) {
      return;
    }
    const observer = new IntersectionObserver(([entry]) => entry?.isIntersecting && loadMoreRef.current(), { rootMargin: "600px" });
    observer.observe(sentinel);
    return () => observer.disconnect();
  }, [state.error, page.nextCursor]);

  return (
    <div className={styles.explore}>
      <nav className={styles.areas} aria-label="Áreas">
        {[{ slug: undefined, name: "Tudo" }, ...areas].map((option) => (
          <Link
            key={option.slug ?? "tudo"}
            href={option.slug ? `/explorar?area=${option.slug}` : "/explorar"}
            className={styles.chip}
            aria-current={option.slug === area ? "page" : undefined}
            scroll={false}
          >
            {option.name}
          </Link>
        ))}
      </nav>

      {page.items.length === 0 ? (
        <div className={styles.empty}>
          <p>Nenhuma quest nesta área ainda.</p>
          <Link href="/nova" className={`${button.button} ${button.primary}`}>
            Criar a primeira
          </Link>
        </div>
      ) : (
        <ul className={styles.grid}>
          {page.items.map((quest) => (
            <li key={quest.id}>
              <Link href={`/quest/${quest.id}`} className={styles.tile} prefetch={false}>
                <QuestArt type={quest.type} className={styles.art} />
                <span className={styles.caption}>
                  <small data-type={quest.type}>{TYPES[quest.type].name}</small>
                  <span className={styles.title}>{quest.title}</span>
                </span>
              </Link>
            </li>
          ))}
        </ul>
      )}

      <div ref={sentinelRef} className={styles.more}>
        {page.nextCursor && (
          <button type="button" className={`${button.button} ${button.quiet}`} onClick={() => loadMore()} disabled={state.loading}>
            {state.loading ? "Carregando..." : "Mostrar mais quests"}
          </button>
        )}
        <p role="status">{state.error}</p>
      </div>
    </div>
  );
}
