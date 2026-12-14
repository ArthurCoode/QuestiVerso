"use client";

import { useState } from "react";
import { apiGet } from "@/lib/api-client";
import { ApiError } from "@/lib/api-error";
import { formatDate, hostOf } from "@/lib/format";
import type { Contribution, DepthLevel, Page } from "@/lib/types";
import { ANGLE_NAMES } from "@/lib/vocabulary";
import button from "./button.module.css";
import styles from "./contribution-list.module.css";
import { RichText } from "./rich-text";
import { ThinkButton } from "./think-button";

type Props = { questId: string; level: DepthLevel; firstPage: Page<Contribution>; userId: string | null };

export function ContributionList({ questId, level, firstPage, userId }: Props) {
  const [page, setPage] = useState(firstPage);
  const [state, setState] = useState<{ loading: boolean; error?: string }>({ loading: false });

  async function loadMore() {
    setState({ loading: true });
    try {
      const params = new URLSearchParams({ level, cursor: page.nextCursor ?? "" });
      const next = await apiGet<Page<Contribution>>(`/api/quests/${questId}/contributions?${params}`);
      setPage((current) => {
        const known = new Set(current.items.map((item) => item.id));
        return { items: [...current.items, ...next.items.filter((item) => !known.has(item.id))], nextCursor: next.nextCursor };
      });
      setState({ loading: false });
    } catch (error) {
      setState({ loading: false, error: error instanceof ApiError ? error.message : "Não foi possível carregar." });
    }
  }

  return (
    <>
      <ul className={styles.list}>
        {page.items.map((contribution) => (
          <li key={contribution.id}>
            <article className={styles.contribution}>
              <p className={styles.byline}>
                <strong>{contribution.author.displayName}</strong>
                <span>{ANGLE_NAMES[contribution.angle]}</span>
                <time dateTime={contribution.createdAt}>{formatDate(contribution.createdAt)}</time>
              </p>
              <RichText text={contribution.body} />
              {contribution.sources.length > 0 && (
                <div className={styles.sources}>
                  <h3>Fontes</h3>
                  <ul>
                    {contribution.sources.map((source, index) => (
                      <li key={index}>
                        <a href={source.url} target="_blank" rel="noopener noreferrer nofollow ugc">
                          {source.title ?? hostOf(source.url)}
                        </a>
                        {source.title && <span> {hostOf(source.url)}</span>}
                      </li>
                    ))}
                  </ul>
                </div>
              )}
              <ThinkButton contribution={contribution} userId={userId} returnTo={`/quest/${questId}?nivel=${level}`} />
            </article>
          </li>
        ))}
      </ul>
      {(page.nextCursor || state.error) && (
        <div className={styles.more}>
          {page.nextCursor && (
            <button type="button" className={`${button.button} ${button.quiet}`} onClick={loadMore} disabled={state.loading}>
              {state.loading ? "Carregando..." : "Mostrar mais respostas"}
            </button>
          )}
          <p role="status">{state.error}</p>
        </div>
      )}
    </>
  );
}
