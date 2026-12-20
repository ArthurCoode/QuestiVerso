"use client";

import Link from "next/link";
import { useEffect, useState } from "react";
import { apiSend } from "@/lib/api-client";
import { timeAgo } from "@/lib/format";
import { describeNotification, NOTIFICATIONS_READ_EVENT } from "@/lib/notifications";
import type { AppNotification, NotificationPage } from "@/lib/types";
import { usePaged } from "@/lib/use-paged";
import { Avatar } from "./avatar";
import { Icon } from "./icons";
import styles from "./notifications.module.css";

export function NotificationList({ firstPage }: { firstPage: NotificationPage }) {
  const { page, loading, error, loadMore, sentinelRef } = usePaged<AppNotification>(
    firstPage,
    (cursor) => `/api/me/notifications?cursor=${encodeURIComponent(cursor)}`,
    (item) => item.id,
  );
  const [unread] = useState(firstPage.unread);

  useEffect(() => {
    if (unread === 0) {
      return;
    }
    apiSend("POST", "/api/me/notifications/read", {})
      .then(() => window.dispatchEvent(new Event(NOTIFICATIONS_READ_EVENT)))
      .catch(() => undefined);
  }, [unread]);

  if (page.items.length === 0) {
    return (
      <div className={styles.empty}>
        <Icon name="bell" />
        <p>Nada por aqui ainda.</p>
        <p className={styles.soft}>Quando alguém responder suas quests, seguir você ou disser que sua resposta fez pensar, o aviso aparece aqui.</p>
      </div>
    );
  }

  return (
    <>
      {unread > 0 && (
        <p className={styles.summary} role="status">
          {unread === 1 ? "1 aviso novo" : `${unread} avisos novos`}
        </p>
      )}
      <ol className={styles.list} aria-label="Avisos">
        {page.items.map((notification) => (
          <li key={notification.id}>
            <Item notification={notification} />
          </li>
        ))}
      </ol>
      <div ref={sentinelRef} />
      {page.nextCursor && (
        <div className={styles.more}>
          {error ? <p role="alert">{error}</p> : null}
          <button type="button" onClick={loadMore} disabled={loading}>
            {loading ? "Carregando..." : "Ver mais"}
          </button>
        </div>
      )}
    </>
  );
}

function Item({ notification }: { notification: AppNotification }) {
  const { actor, text } = describeNotification(notification);
  const body = (
    <>
      {notification.actor ? (
        <Avatar name={notification.actor.displayName} src={notification.actor.avatar} />
      ) : (
        <span className={styles.system} aria-hidden="true">
          <Icon name={notification.type === "moderation" ? "shield" : "bell"} />
        </span>
      )}
      <span className={styles.text}>
        <span>
          {actor && <b>{actor} </b>}
          {text}
        </span>
        {notification.excerpt && <span className={styles.excerpt}>“{notification.excerpt}”</span>}
        <time dateTime={notification.createdAt}>{timeAgo(notification.createdAt)}</time>
      </span>
      {!notification.read && <span className={styles.dot} aria-label="Novo" />}
    </>
  );
  return notification.link ? (
    <Link href={notification.link} className={styles.item} data-unread={notification.read ? undefined : ""}>
      {body}
    </Link>
  ) : (
    <div className={styles.item} data-unread={notification.read ? undefined : ""}>
      {body}
    </div>
  );
}
