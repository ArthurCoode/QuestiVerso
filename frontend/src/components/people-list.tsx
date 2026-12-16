"use client";

import Link from "next/link";
import { useState } from "react";
import { usePaged } from "@/lib/use-paged";
import type { Page, Person } from "@/lib/types";
import { Avatar } from "./avatar";
import button from "./button.module.css";
import { FollowButton } from "./follow-button";
import styles from "./profile.module.css";

type Props = {
  username: string;
  list: "followers" | "following";
  firstPage: Page<Person>;
  userId: string | null;
  returnTo: string;
  emptyText: string;
};

type RowProps = { person: Person; userId: string | null; returnTo: string; onError: (message: string) => void };

export function PersonRow({ person, userId, returnTo, onError }: RowProps) {
  return (
    <li className={styles.person}>
      <Link href={`/u/${person.username}`} className={styles.personLink}>
        <Avatar name={person.displayName} src={person.avatar} />
        <span>
          <strong>{person.displayName}</strong>
          <small>@{person.username}</small>
          {person.bio && <span className={styles.personBio}>{person.bio}</span>}
        </span>
      </Link>
      {person.id !== userId && (
        <FollowButton
          username={person.username}
          displayName={person.displayName}
          followedByMe={person.followedByMe}
          signedIn={userId !== null}
          returnTo={returnTo}
          compact
          onError={onError}
        />
      )}
    </li>
  );
}

export function PeopleList({ username, list, firstPage, userId, returnTo, emptyText }: Props) {
  const [error, setError] = useState("");
  const { page, loading, error: loadError, loadMore, sentinelRef } = usePaged(
    firstPage,
    (cursor) => `/api/users/${encodeURIComponent(username)}/${list}?cursor=${encodeURIComponent(cursor)}`,
    (person) => person.id,
  );

  if (page.items.length === 0) {
    return (
      <div className={styles.empty}>
        <p>{emptyText}</p>
      </div>
    );
  }

  return (
    <>
      <p role="status" className={styles.error}>
        {error}
      </p>
      <ul className={styles.people}>
        {page.items.map((person) => (
          <PersonRow key={person.id} person={person} userId={userId} returnTo={returnTo} onError={setError} />
        ))}
      </ul>
      <div ref={sentinelRef} className={styles.more}>
        {page.nextCursor && (
          <button type="button" className={`${button.button} ${button.quiet}`} onClick={loadMore} disabled={loading}>
            {loading ? "Carregando..." : "Mostrar mais pessoas"}
          </button>
        )}
        <p role="status">{loadError}</p>
      </div>
    </>
  );
}
