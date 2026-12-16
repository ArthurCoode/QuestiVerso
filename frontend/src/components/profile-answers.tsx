"use client";

import Link from "next/link";
import { formatDate } from "@/lib/format";
import { usePaged } from "@/lib/use-paged";
import type { AuthoredAnswer, Page } from "@/lib/types";
import { ANGLE_NAMES, LEVELS } from "@/lib/vocabulary";
import button from "./button.module.css";
import { EditedBadge } from "./edited-badge";
import styles from "./profile.module.css";

type Props = { username: string; firstPage: Page<AuthoredAnswer>; isMe: boolean };

export function ProfileAnswers({ username, firstPage, isMe }: Props) {
  const { page, loading, error, loadMore, sentinelRef } = usePaged(
    firstPage,
    (cursor) => `/api/users/${encodeURIComponent(username)}/contributions?cursor=${encodeURIComponent(cursor)}`,
    (item) => item.contribution.id,
  );

  if (page.items.length === 0) {
    return (
      <div className={styles.empty}>
        <p>{isMe ? "Você ainda não respondeu nenhuma quest." : "Nenhuma resposta por aqui ainda."}</p>
      </div>
    );
  }

  return (
    <>
      <ul className={styles.answers} aria-label="Respostas">
        {page.items.map(({ contribution, quest }) => (
          <li key={contribution.id}>
            <Link href={`/quest/${quest.id}?nivel=${contribution.depthLevel}`} className={styles.answer} data-level={contribution.depthLevel}>
              <span className={styles.meta}>
                <b>{LEVELS[contribution.depthLevel].name}</b>
                <span>{ANGLE_NAMES[contribution.angle]}</span>
                <time dateTime={contribution.createdAt}>{formatDate(contribution.createdAt)}</time>
                <EditedBadge at={contribution.editedAt} />
              </span>
              <span className={styles.quest}>{quest.title}</span>
              <span className={styles.excerpt}>{contribution.body}</span>
              {contribution.thinkCount > 0 && (
                <span className={styles.thinks}>
                  {contribution.thinkCount} {contribution.thinkCount === 1 ? "pessoa pensou" : "pessoas pensaram"}
                </span>
              )}
            </Link>
          </li>
        ))}
      </ul>
      <div ref={sentinelRef} className={styles.more}>
        {page.nextCursor && (
          <button type="button" className={`${button.button} ${button.quiet}`} onClick={loadMore} disabled={loading}>
            {loading ? "Carregando..." : "Mostrar mais respostas"}
          </button>
        )}
        <p role="status">{error}</p>
      </div>
    </>
  );
}
