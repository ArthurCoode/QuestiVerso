"use client";

import Link from "next/link";
import { useEffect, useState } from "react";
import { apiGet } from "@/lib/api-client";
import { ApiError } from "@/lib/api-error";
import { formatDate, hostOf } from "@/lib/format";
import type { Contribution, DepthLevel, Page } from "@/lib/types";
import { ANGLE_NAMES } from "@/lib/vocabulary";
import { ActionMenu } from "./action-menu";
import { Avatar } from "./avatar";
import button from "./button.module.css";
import styles from "./contribution-list.module.css";
import { EditedBadge } from "./edited-badge";
import { RichText } from "./rich-text";
import { ThinkButton } from "./think-button";

type Props = {
  questId: string;
  level: DepthLevel;
  userId: string | null;
  onEdit: (contribution: Contribution) => void;
  onDelete: (contribution: Contribution) => void;
  onReport: (contribution: Contribution) => void;
};

type State = { page?: Page<Contribution>; loading: boolean; error?: string };

function messageOf(error: unknown): string {
  return error instanceof ApiError ? error.message : "Não foi possível carregar as respostas.";
}

function contributionsPath(questId: string, level: DepthLevel, cursor?: string | null): string {
  const params = new URLSearchParams({ level });
  if (cursor) {
    params.set("cursor", cursor);
  }
  return `/api/quests/${encodeURIComponent(questId)}/contributions?${params}`;
}

export function ContributionList({ questId, level, userId, onEdit, onDelete, onReport }: Props) {
  const [state, setState] = useState<State>({ loading: true });
  const [reactionError, setReactionError] = useState<{ id: string; message: string } | null>(null);
  const [attempt, setAttempt] = useState(0);

  useEffect(() => {
    let active = true;
    apiGet<Page<Contribution>>(contributionsPath(questId, level)).then(
      (page) => active && setState({ page, loading: false }),
      (error) => active && setState({ loading: false, error: messageOf(error) }),
    );
    return () => {
      active = false;
    };
  }, [questId, level, attempt]);

  async function loadMore() {
    const current = state.page;
    if (!current?.nextCursor) {
      return;
    }
    setState({ page: current, loading: true });
    try {
      const next = await apiGet<Page<Contribution>>(contributionsPath(questId, level, current.nextCursor));
      const known = new Set(current.items.map((item) => item.id));
      setState({
        page: { items: [...current.items, ...next.items.filter((item) => !known.has(item.id))], nextCursor: next.nextCursor },
        loading: false,
      });
    } catch (error) {
      setState({ page: current, loading: false, error: messageOf(error) });
    }
  }

  if (!state.page) {
    return state.error ? (
      <div className={styles.state} role="alert">
        <p>{state.error}</p>
        <button
          type="button"
          className={`${button.button} ${button.quiet}`}
          onClick={() => {
            setState({ loading: true });
            setAttempt(attempt + 1);
          }}
        >
          Tentar de novo
        </button>
      </div>
    ) : (
      <p className={styles.state} aria-busy="true">
        Carregando respostas...
      </p>
    );
  }

  const { items, nextCursor } = state.page;
  const returnTo = `/quest/${questId}?nivel=${level}`;

  if (items.length === 0) {
    return <p className={styles.state}>Ninguém respondeu neste nível ainda. A primeira resposta pode ser sua.</p>;
  }

  return (
    <>
      <ul className={styles.list}>
        {items.map((contribution) => (
          <li key={contribution.id}>
            <article id={`resposta-${contribution.id}`} className={styles.item} aria-label={`Resposta de ${contribution.author.displayName}`}>
              <Avatar name={contribution.author.displayName} src={contribution.author.avatar} />
              <div className={styles.main}>
                <p className={styles.byline}>
                  <Link href={`/u/${contribution.author.username}`} className={styles.authorLink}>
                    <strong>{contribution.author.displayName}</strong>
                  </Link>
                  <span>{ANGLE_NAMES[contribution.angle]}</span>
                  <time dateTime={contribution.createdAt}>{formatDate(contribution.createdAt)}</time>
                  <EditedBadge at={contribution.editedAt} />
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
                {reactionError?.id === contribution.id && (
                  <p role="status" className={styles.reactionError}>
                    {reactionError.message}
                  </p>
                )}
              </div>
              <div className={styles.side}>
                {userId === contribution.author.id ? (
                  <ActionMenu
                    label="Opções da resposta"
                    actions={[
                      { label: "Editar", icon: "edit", onSelect: () => onEdit(contribution) },
                      { label: "Apagar", icon: "trash", danger: true, onSelect: () => onDelete(contribution) },
                    ]}
                  />
                ) : (
                  userId && (
                    <ActionMenu
                      label="Opções da resposta"
                      actions={[{ label: "Denunciar", icon: "flag", danger: true, onSelect: () => onReport(contribution) }]}
                    />
                  )
                )}
                <ThinkButton
                  contribution={contribution}
                  userId={userId}
                  returnTo={returnTo}
                  variant="inline"
                  onError={(message) => setReactionError({ id: contribution.id, message })}
                  onSuccess={() => setReactionError(null)}
                />
              </div>
            </article>
          </li>
        ))}
      </ul>
      {(nextCursor || state.error) && (
        <div className={styles.more}>
          {nextCursor && (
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
