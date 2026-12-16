"use client";

import Link from "next/link";
import { useState } from "react";
import type { Profile } from "@/lib/types";
import { Avatar } from "./avatar";
import button from "./button.module.css";
import { FollowButton } from "./follow-button";
import styles from "./profile.module.css";

type Props = { profile: Profile; signedIn: boolean; isMe: boolean; tab: "quests" | "answers" };

function count(value: number, one: string, many: string) {
  return (
    <>
      <strong>{value.toLocaleString("pt-BR")}</strong> {value === 1 ? one : many}
    </>
  );
}

export function ProfileHeader({ profile, signedIn, isMe, tab }: Props) {
  const [followers, setFollowers] = useState(profile.counts.followers);
  const [error, setError] = useState("");
  const base = `/u/${profile.username}`;

  return (
    <header className={styles.header}>
      <div className={styles.identity}>
        <Avatar name={profile.displayName} size="large" />
        <div>
          <h1 className={styles.name}>{profile.displayName}</h1>
          <p className={styles.handle}>@{profile.username}</p>
        </div>
      </div>

      {profile.bio && <p className={styles.bio}>{profile.bio}</p>}

      <ul className={styles.stats} aria-label="Números do perfil">
        <li>{count(profile.counts.quests, "quest", "quests")}</li>
        <li>{count(profile.counts.answers, "resposta", "respostas")}</li>
        <li>
          <Link href={`${base}/seguidores`}>{count(followers, "seguidor", "seguidores")}</Link>
        </li>
        <li>
          <Link href={`${base}/seguindo`}>{count(profile.counts.following, "seguindo", "seguindo")}</Link>
        </li>
      </ul>

      <div className={styles.actions}>
        {isMe ? (
          <Link href="/conta" className={`${button.button} ${button.quiet}`}>
            Editar perfil
          </Link>
        ) : (
          <FollowButton
            username={profile.username}
            displayName={profile.displayName}
            followedByMe={profile.followedByMe}
            signedIn={signedIn}
            returnTo={base}
            onChange={(result) => {
              setError("");
              setFollowers(result.followers);
            }}
            onError={setError}
          />
        )}
        <p role="status" className={styles.error}>
          {error}
        </p>
      </div>

      <nav className={styles.tabs} aria-label="Conteúdo do perfil">
        <Link href={base} aria-current={tab === "quests" ? "page" : undefined} scroll={false}>
          Quests
        </Link>
        <Link href={`${base}?aba=respostas`} aria-current={tab === "answers" ? "page" : undefined} scroll={false}>
          Respostas
        </Link>
      </nav>
    </header>
  );
}
