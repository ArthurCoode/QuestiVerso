"use client";

import Image from "next/image";
import Link from "next/link";
import { useRouter } from "next/navigation";
import type { MouseEvent, ReactNode } from "react";
import { bestOf, depthOf } from "@/lib/card";
import { totalAnswers } from "@/lib/feed";
import { plural, timeAgo } from "@/lib/format";
import { DEPTH_LEVELS, withoutReviewedMedia, type Contribution, type DepthLevel, type Quest, type QuestSummary, type Reason, type ReportSubject } from "@/lib/types";
import { LEVELS, TYPES } from "@/lib/vocabulary";
import { ActionMenu, type Action } from "./action-menu";
import { Avatar } from "./avatar";
import { EditedBadge } from "./edited-badge";
import { Icon } from "./icons";
import styles from "./quest-card.module.css";
import { RichText } from "./rich-text";
import { ThinkButton } from "./think-button";
import { QuestVideo } from "./quest-video";

export type CardQuest = QuestSummary & Partial<Pick<Quest, "context" | "contributionCounts">>;

type Props = {
  quest: CardQuest;
  top?: Partial<Record<DepthLevel, Contribution | null>>;
  reason?: Reason | null;
  userId: string | null;
  onAnswers: (level: DepthLevel) => void;
  onWormholes: () => void;
  onLabs: () => void;
  onShare: () => void;
  onDelete: () => void;
  onReport: (subject: ReportSubject) => void;
  onError: (message: string) => void;
  eager?: boolean;
};

const INTERACTIVE = "a, button, input, textarea, video, dialog, [role='dialog']";

export function QuestTags({ quest }: { quest: QuestSummary }) {
  return (
    <p className={styles.tags}>
      <span className={styles.type} data-type={quest.type}>
        {TYPES[quest.type].name}
      </span>
      {quest.areas.map((area) => (
        <span key={area.slug} className={styles.tag}>
          {area.name}
        </span>
      ))}
    </p>
  );
}

export function QuestMedia({ quest, title, sizes, tags = true, eager = false }: { quest: QuestSummary; title: ReactNode; sizes: string; tags?: boolean; eager?: boolean }) {
  if (!quest.image) {
    return null;
  }
  return (
    <div className={styles.media}>
      <Image
        src={quest.image}
        alt={quest.imageAlt ?? ""}
        fill
        unoptimized
        sizes={sizes}
        className={styles.photo}
        loading={eager ? "eager" : "lazy"}
        fetchPriority={eager ? "high" : "auto"}
      />
      <div className={styles.over}>
        {title}
        {tags && <QuestTags quest={quest} />}
      </div>
    </div>
  );
}

export function QuestCard({ quest: received, top, reason, userId, onAnswers, onWormholes, onLabs, onShare, onDelete, onReport, onError, eager = false }: Props) {
  const quest = withoutReviewedMedia(received);
  const router = useRouter();
  const href = `/quest/${quest.id}`;
  const titleId = `card-${quest.id}`;
  const best = bestOf(top, reason?.kind === "answered" ? reason.level : null);
  const depth = quest.contributionCounts ? depthOf(quest.contributionCounts) : null;
  const answers = quest.contributionCounts ? totalAnswers(quest.contributionCounts) : 0;
  const area = quest.areas[0];
  const actions: Action[] = [
    { label: "Buracos de minhoca", icon: "wormhole", onSelect: onWormholes },
    { label: "Laboratórios", icon: "lab", onSelect: onLabs },
    { label: "Enviar", icon: "share", onSelect: onShare },
    ...(userId === quest.author.id
      ? [
          { label: "Editar", icon: "edit", onSelect: () => router.push(`/quest/${quest.id}/editar`) } satisfies Action,
          { label: "Apagar", icon: "trash", danger: true, onSelect: onDelete } satisfies Action,
        ]
      : userId
        ? [{ label: "Denunciar", icon: "flag", danger: true, onSelect: () => onReport({ type: "quest", id: quest.id, label: quest.title }) } satisfies Action]
        : []),
  ];

  function open(event: MouseEvent<HTMLElement>) {
    const target = event.target as HTMLElement;
    if (target.closest(INTERACTIVE) || window.getSelection()?.toString()) {
      return;
    }
    router.push(href);
  }

  const title = (
    <h2 id={titleId} className={styles.title}>
      <Link href={href} prefetch={false}>
        {quest.title}
      </Link>
    </h2>
  );

  return (
    <article className={styles.card} data-quest={quest.id} data-media={quest.image ? "" : undefined} aria-labelledby={titleId} onClick={open}>
      {reason && (
        <p className={styles.reason}>
          <Icon name="person" />
          <span>
            <Link href={`/u/${reason.actor.username}`}>{reason.actor.displayName}</Link>{" "}
            {reason.kind === "created" ? "criou esta quest" : `respondeu ${reason.level ? LEVELS[reason.level].in : ""}`}
          </span>
        </p>
      )}
      <header className={styles.head}>
        <Link href={`/u/${quest.author.username}`} className={styles.avatar} tabIndex={-1} aria-hidden="true">
          <Avatar name={quest.author.displayName} src={quest.author.avatar} size="small" />
        </Link>
        <div className={styles.who}>
          <Link href={`/u/${quest.author.username}`} className={styles.name}>
            <b>{quest.author.displayName}</b>
            <span>@{quest.author.username}</span>
          </Link>
          <p className={styles.meta}>
            {area && <span>{area.name} · </span>}
            <time dateTime={quest.createdAt} suppressHydrationWarning>
              {timeAgo(quest.createdAt)}
            </time>
            <EditedBadge at={quest.editedAt} />
          </p>
        </div>
        <span className={styles.type} data-type={quest.type}>
          {TYPES[quest.type].name}
        </span>
        <ActionMenu label="Opções da quest" actions={actions} className={styles.menu} />
      </header>

      {quest.image ? <QuestMedia quest={quest} title={title} tags={false} eager={eager} sizes="(min-width: 56rem) 34rem, 90vw" /> : title}
      {quest.video && <QuestVideo video={quest.video} title={quest.title} />}
      {quest.context && <p className={styles.context}>{quest.context}</p>}

      {best && (
        <div className={styles.best}>
          <p className={styles.bestHead}>
            {best.author.displayName} <span>{LEVELS[best.depthLevel].in}</span>
          </p>
          <div className={styles.bestBody}>
            <RichText text={best.body} />
          </div>
        </div>
      )}

      {depth && (
        <div className={styles.depth}>
          <ol className={styles.levels} aria-hidden="true">
            {DEPTH_LEVELS.map((level, index) => (
              <li key={level} data-reached={depth.reached[index] ? "" : undefined} />
            ))}
          </ol>
          <p>
            <span>{depth.answered} de 4 níveis respondidos</span>
            <span>{answers > 0 ? plural(answers, "resposta", "respostas") : "Ninguém desceu ainda"}</span>
          </p>
        </div>
      )}

      <footer className={styles.actions}>
        {best ? (
          <ThinkButton key={best.id} contribution={best} userId={userId} returnTo={href} variant="card" onError={onError} />
        ) : answers > 0 ? (
          <button type="button" className={styles.secondary} onClick={() => onAnswers(depth?.shallowest ?? "surface")}>
            Ver {plural(answers, "resposta", "respostas")}
          </button>
        ) : (
          <Link href={href} prefetch={false} className={styles.secondary}>
            Responder primeiro
          </Link>
        )}
        <button
          type="button"
          className={styles.primary}
          title="Ver as respostas, do nível mais simples ao mais técnico"
          onClick={() => onAnswers(depth?.shallowest ?? "surface")}
        >
          Descer na toca
        </button>
      </footer>
    </article>
  );
}
