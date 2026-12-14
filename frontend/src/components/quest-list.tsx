"use client";

import Link from "next/link";
import { useState } from "react";
import { apiGet } from "@/lib/api-client";
import { ApiError } from "@/lib/api-error";
import { formatDate } from "@/lib/format";
import type { Page, QuestSummary } from "@/lib/types";
import { TYPES } from "@/lib/vocabulary";
import button from "./button.module.css";
import { PendingHint } from "./pending-hint";
import styles from "./quest-list.module.css";

type Props = { firstPage: Page<QuestSummary>; query: string };

export function QuestList({ firstPage, query }: Props) {
  const [page, setPage] = useState(firstPage);
  const [state, setState] = useState<{ loading: boolean; error?: string }>({ loading: false });

  async function loadMore() {
    setState({ loading: true });
    try {
      const params = new URLSearchParams(query);
      params.set("cursor", page.nextCursor ?? "");
      const next = await apiGet<Page<QuestSummary>>(`/api/quests?${params}`);
      setPage((current) => ({ items: [...current.items, ...next.items], nextCursor: next.nextCursor }));
      setState({ loading: false });
    } catch (error) {
      setState({ loading: false, error: error instanceof ApiError ? error.message : "Não foi possível carregar." });
    }
  }

  return (
    <>
      <ul className={styles.list}>
        {page.items.map((quest) => (
          <li key={quest.id} className={styles.item}>
            <p className={styles.type} data-type={quest.type}>
              {TYPES[quest.type].name}
            </p>
            <div>
              <h2 className={styles.title}>
                <Link href={`/quest/${quest.id}`} prefetch={false}>
                  {quest.title}
                  <PendingHint />
                </Link>
              </h2>
              <p className={styles.meta}>
                {quest.areas.map((area) => area.name).join(", ")}
                <span>
                  {quest.author.displayName}, <time dateTime={quest.createdAt}>{formatDate(quest.createdAt)}</time>
                </span>
              </p>
            </div>
          </li>
        ))}
      </ul>
      <div className={styles.more}>
        {page.nextCursor && (
          <button type="button" className={`${button.button} ${button.quiet}`} onClick={loadMore} disabled={state.loading}>
            {state.loading ? "Carregando..." : "Mostrar mais quests"}
          </button>
        )}
        <p role="status" className={styles.error}>
          {state.error}
        </p>
      </div>
    </>
  );
}
