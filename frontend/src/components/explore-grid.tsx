"use client";

import Image from "next/image";
import Link from "next/link";
import { useEffect, useRef, useState } from "react";
import { apiGet } from "@/lib/api-client";
import { ApiError } from "@/lib/api-error";
import type { Area, Page, QuestSummary } from "@/lib/types";
import { TYPES } from "@/lib/vocabulary";
import button from "./button.module.css";
import styles from "./explore-grid.module.css";
import { Icon } from "./icons";
import { PeopleSearch } from "./people-search";
import { QuestArt } from "./quest-art";

type Props = { areas: Area[]; area?: string; firstPage: Page<QuestSummary>; userId: string | null; initialSearch?: string };

export function ExploreGrid({ areas, area, firstPage, userId, initialSearch = "" }: Props) {
  const sentinelRef = useRef<HTMLDivElement>(null);
  const areasRef = useRef<HTMLElement>(null);
  const [search, setSearch] = useState(initialSearch);
  const term = search.trim();

  useEffect(() => {
    const bar = areasRef.current;
    const active = bar?.querySelector<HTMLElement>("[aria-current='page']");
    if (!bar || !active) {
      return;
    }
    const left = active.offsetLeft - bar.offsetLeft;
    const right = left + active.offsetWidth;
    if (left < bar.scrollLeft || right > bar.scrollLeft + bar.clientWidth) {
      bar.scrollLeft = left - (bar.clientWidth - active.offsetWidth) / 2;
    }
  }, [area, term]);

  useEffect(() => {
    const url = new URL(window.location.href);
    if (term) {
      url.searchParams.set("busca", term);
    } else {
      url.searchParams.delete("busca");
    }
    window.history.replaceState(window.history.state, "", url);
  }, [term]);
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
  }, [state.error, page.nextCursor, term]);

  return (
    <div className={styles.explore}>
      <div className={styles.top}>
        <form role="search" className={styles.search} onSubmit={(event) => event.preventDefault()}>
          <Icon name="search" />
          <label htmlFor="buscar-pessoas" className="visually-hidden">
            Buscar quests e pessoas
          </label>
          <input
            id="buscar-pessoas"
            type="search"
            value={search}
            onChange={(event) => setSearch(event.target.value)}
            placeholder="Buscar quests ou pessoas"
            maxLength={60}
            autoComplete="off"
            enterKeyHint="search"
          />
          {search && (
            <button type="button" className={styles.clear} onClick={() => setSearch("")} aria-label="Limpar busca">
              <Icon name="close" />
            </button>
          )}
        </form>
        {!term && (
          <nav ref={areasRef} className={styles.areas} aria-label="Áreas">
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
        )}
      </div>

      {term ? (
        <PeopleSearch term={term} userId={userId} />
      ) : (
        <>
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
                    {quest.image && !quest.imageReviewing ? (
                      <Image src={quest.image} alt={quest.imageAlt ?? ""} fill unoptimized sizes="(min-width: 56rem) 20rem, 50vw" className={`${styles.art} ${styles.photo}`} />
                    ) : (
                      <QuestArt type={quest.type} className={styles.art} />
                    )}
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
        </>
      )}
    </div>
  );
}
