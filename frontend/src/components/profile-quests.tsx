"use client";

import Link from "next/link";
import { usePaged } from "@/lib/use-paged";
import type { Page, QuestSummary } from "@/lib/types";
import { TYPES } from "@/lib/vocabulary";
import button from "./button.module.css";
import grid from "./explore-grid.module.css";
import styles from "./profile.module.css";
import { QuestArt } from "./quest-art";

type Props = { username: string; firstPage: Page<QuestSummary>; isMe: boolean };

export function ProfileQuests({ username, firstPage, isMe }: Props) {
  const { page, loading, error, loadMore, sentinelRef } = usePaged(
    firstPage,
    (cursor) => `/api/quests?author=${encodeURIComponent(username)}&cursor=${encodeURIComponent(cursor)}`,
    (quest) => quest.id,
  );

  if (page.items.length === 0) {
    return (
      <div className={styles.empty}>
        <p>{isMe ? "Você ainda não criou nenhuma quest." : "Nenhuma quest por aqui ainda."}</p>
        {isMe && (
          <Link href="/nova" className={`${button.button} ${button.primary}`}>
            Criar quest
          </Link>
        )}
      </div>
    );
  }

  return (
    <>
      <ul className={`${grid.grid} ${styles.grid}`} aria-label="Quests">
        {page.items.map((quest) => (
          <li key={quest.id}>
            <Link href={`/quest/${quest.id}`} className={grid.tile} prefetch={false}>
              <QuestArt type={quest.type} className={grid.art} />
              <span className={grid.caption}>
                <small data-type={quest.type}>{TYPES[quest.type].name}</small>
                <span className={grid.title}>{quest.title}</span>
              </span>
            </Link>
          </li>
        ))}
      </ul>
      <div ref={sentinelRef} className={grid.more}>
        {page.nextCursor && (
          <button type="button" className={`${button.button} ${button.quiet}`} onClick={loadMore} disabled={loading}>
            {loading ? "Carregando..." : "Mostrar mais quests"}
          </button>
        )}
        <p role="status">{error}</p>
      </div>
    </>
  );
}
