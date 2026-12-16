"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useState } from "react";
import { apiSend } from "@/lib/api-client";
import { ApiError } from "@/lib/api-error";
import type { Profile, ReportSubject } from "@/lib/types";
import { ActionMenu } from "./action-menu";
import { Avatar } from "./avatar";
import button from "./button.module.css";
import { ConfirmDialog } from "./confirm-dialog";
import { FollowButton } from "./follow-button";
import styles from "./profile.module.css";
import { ReportDialog } from "./report-dialog";

type Props = { profile: Profile; signedIn: boolean; isMe: boolean; tab: "quests" | "answers" };

function count(value: number, one: string, many: string) {
  return (
    <>
      <strong>{value.toLocaleString("pt-BR")}</strong> {value === 1 ? one : many}
    </>
  );
}

export function ProfileHeader({ profile, signedIn, isMe, tab }: Props) {
  const router = useRouter();
  const [followers, setFollowers] = useState(profile.counts.followers);
  const [error, setError] = useState("");
  const [blocking, setBlocking] = useState(false);
  const [unblocking, setUnblocking] = useState(false);
  const [reporting, setReporting] = useState<ReportSubject | null>(null);
  const base = `/u/${profile.username}`;
  const path = `/api/users/${encodeURIComponent(profile.username)}/block`;

  async function block(): Promise<string | null> {
    try {
      await apiSend("PUT", path);
      setBlocking(false);
      router.refresh();
      return null;
    } catch (failure) {
      return failure instanceof ApiError ? failure.message : "Não foi possível bloquear agora.";
    }
  }

  async function unblock() {
    setUnblocking(true);
    setError("");
    try {
      await apiSend("DELETE", path);
      router.refresh();
    } catch (failure) {
      setError(failure instanceof ApiError ? failure.message : "Não foi possível desbloquear agora.");
    } finally {
      setUnblocking(false);
    }
  }

  return (
    <header className={styles.header}>
      <div className={styles.identity}>
        <Avatar name={profile.displayName} size="large" />
        <div>
          <h1 className={styles.name}>{profile.displayName}</h1>
          <p className={styles.handle}>@{profile.username}</p>
        </div>
        {signedIn && !isMe && (
          <ActionMenu
            label={`Opções do perfil de ${profile.displayName}`}
            className={styles.menu}
            actions={[
              ...(profile.blockedByMe
                ? [{ label: "Desbloquear", icon: "block" as const, onSelect: unblock }]
                : [{ label: "Bloquear", icon: "block" as const, danger: true, onSelect: () => setBlocking(true) }]),
              {
                label: "Denunciar",
                icon: "flag",
                danger: true,
                onSelect: () => setReporting({ type: "user", id: profile.id, label: `${profile.displayName} (@${profile.username})` }),
              },
            ]}
          />
        )}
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
        ) : profile.blockedByMe ? (
          <>
            <p className={styles.blocked}>Você bloqueou esta pessoa. Vocês não veem o que o outro publica.</p>
            <button type="button" className={`${button.button} ${button.quiet}`} onClick={unblock} disabled={unblocking}>
              {unblocking ? "Desbloqueando..." : "Desbloquear"}
            </button>
          </>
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

      <ConfirmDialog
        open={blocking}
        title={`Bloquear ${profile.displayName}?`}
        text="Vocês deixam de se seguir e não veem mais o que o outro publica, nem os laboratórios um do outro. A pessoa não é avisada."
        confirmLabel="Bloquear"
        pendingLabel="Bloqueando..."
        onConfirm={block}
        onClose={() => setBlocking(false)}
      />
      <ReportDialog subject={reporting} onClose={() => setReporting(null)} />
    </header>
  );
}
