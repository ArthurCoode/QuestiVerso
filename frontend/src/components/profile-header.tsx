"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useState } from "react";
import { apiSend } from "@/lib/api-client";
import { ApiError } from "@/lib/api-error";
import { shareLink } from "@/lib/share";
import type { Profile, ReportSubject } from "@/lib/types";
import { ActionMenu } from "./action-menu";
import { Avatar } from "./avatar";
import { ConfirmDialog } from "./confirm-dialog";
import { FollowButton } from "./follow-button";
import { Icon } from "./icons";
import { ProfileEditor, type Draft } from "./profile-editor";
import styles from "./profile.module.css";
import { ReportDialog } from "./report-dialog";

type Props = { profile: Profile; signedIn: boolean; isMe: boolean; tab: "quests" | "answers"; startEditing?: boolean };

function count(value: number, one: string, many: string) {
  return (
    <>
      <strong>{value.toLocaleString("pt-BR")}</strong> <span>{value === 1 ? one : many}</span>
    </>
  );
}

export function ProfileHeader({ profile, signedIn, isMe, tab, startEditing = false }: Props) {
  const router = useRouter();
  const [followers, setFollowers] = useState(profile.counts.followers);
  const [error, setError] = useState("");
  const [status, setStatus] = useState("");
  const [blocking, setBlocking] = useState(false);
  const [unblocking, setUnblocking] = useState(false);
  const [reporting, setReporting] = useState<ReportSubject | null>(null);
  const [editing, setEditing] = useState(isMe && startEditing);
  const [draft, setDraft] = useState<Draft | null>(null);
  const shown = draft ?? { displayName: profile.displayName, bio: profile.bio ?? "", avatar: profile.avatar ?? null };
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

  async function share() {
    const result = await shareLink(`${profile.displayName} no QuestiVerso`, base);
    setStatus(result === "copied" ? "Link do perfil copiado." : result === "failed" ? "Não conseguimos copiar o link." : "");
  }

  function closeEditor(saved: boolean) {
    setEditing(false);
    setDraft(null);
    if (startEditing) {
      router.replace(base, { scroll: false });
    }
    if (saved) {
      setStatus("Perfil atualizado.");
      router.refresh();
    }
  }

  return (
    <header className={styles.header}>
      <div className={styles.bar}>
        <h1>
          {shown.displayName}
          {profile.privateProfile && (
            <span className={styles.lock} title="Perfil privado">
              <Icon name="lock" />
              <span className="visually-hidden">Perfil privado</span>
            </span>
          )}
        </h1>
        {isMe && (
          <Link href="/configuracoes" className={styles.icon} aria-label="Configurações">
            <Icon name="gear" />
          </Link>
        )}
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

      <div className={styles.row}>
        <Avatar name={shown.displayName} src={shown.avatar} size="large" />
        <ul className={styles.stats} aria-label="Números do perfil">
          <li>{count(profile.counts.quests, "quest", "quests")}</li>
          <li>{count(profile.counts.answers, "resposta", "respostas")}</li>
          <li>
            {profile.contentVisible ? <Link href={`${base}/seguidores`}>{count(followers, "seguidor", "seguidores")}</Link> : count(followers, "seguidor", "seguidores")}
          </li>
          <li>
            {profile.contentVisible ? (
              <Link href={`${base}/seguindo`}>{count(profile.counts.following, "seguindo", "seguindo")}</Link>
            ) : (
              count(profile.counts.following, "seguindo", "seguindo")
            )}
          </li>
        </ul>
      </div>

      <div>
        <p className={styles.name}>{shown.displayName}</p>
        <p className={styles.handle}>@{profile.username}</p>
        {shown.bio && <p className={styles.bio}>{shown.bio}</p>}
      </div>

      <div className={styles.actions}>
        {isMe ? (
          <>
            <button type="button" className={styles.soft} onClick={() => setEditing(true)}>
              Editar perfil
            </button>
            <button type="button" className={styles.soft} onClick={share}>
              Compartilhar perfil
            </button>
            {profile.privateProfile && (
              <Link href="/pedidos" className={styles.soft}>
                {profile.pendingRequests ? `Pedidos para seguir (${profile.pendingRequests})` : "Pedidos para seguir"}
              </Link>
            )}
          </>
        ) : profile.blockedByMe ? (
          <>
            <p className={styles.blocked}>Você bloqueou esta pessoa. Vocês não veem o que o outro publica.</p>
            <button type="button" className={styles.soft} onClick={unblock} disabled={unblocking}>
              {unblocking ? "Desbloqueando..." : "Desbloquear"}
            </button>
          </>
        ) : (
          <FollowButton
            username={profile.username}
            displayName={profile.displayName}
            followedByMe={profile.followedByMe}
            requestedByMe={profile.requestedByMe}
            signedIn={signedIn}
            returnTo={base}
            onChange={(result) => {
              setError("");
              setFollowers(result.followers);
            }}
            onError={setError}
          />
        )}
        <p role="status" className={styles.handle}>
          {status}
        </p>
        <p role="alert" className={styles.error}>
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

      {isMe && <ProfileEditor open={editing} profile={profile} onDraft={setDraft} onClose={closeEditor} />}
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
