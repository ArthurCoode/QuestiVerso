"use client";

import Link from "next/link";
import { useState } from "react";
import { loginPath } from "@/lib/params";
import { toggleReaction, useReaction } from "@/lib/reaction-store";
import type { Contribution } from "@/lib/types";
import { Icon } from "./icons";
import styles from "./think-button.module.css";

type Props = {
  contribution: Contribution;
  userId: string | null;
  returnTo: string;
  variant: "inline" | "row" | "card";
  onError?: (message: string) => void;
  onSuccess?: () => void;
};

export function ThinkButton({ contribution, userId, returnTo, variant, onError, onSuccess }: Props) {
  const reaction = useReaction(contribution);
  const [pending, setPending] = useState(false);
  const [pops, setPops] = useState(0);
  const [error, setError] = useState<string>();

  const look = styles;
  const actionClass = variant === "inline" ? styles.action : `${styles.action} ${styles[variant]}`;
  const content = (label: string) => (
    <>
      <span className={variant === "card" ? undefined : "visually-hidden"}>{variant === "card" ? `${label} ·` : label}</span>
      <span key={pops} className={look.bubble} data-pop={pops > 0 && reaction.reactedByMe ? "" : undefined}>
        <Icon name="think" />
      </span>
      <span className={look.count}>{reaction.thinkCount}</span>
    </>
  );

  if (userId === contribution.author.id) {
    const own = "Você não pode marcar a própria resposta";
    return (
      <span className={styles.wrapper}>
        <button
          type="button"
          className={actionClass}
          data-static=""
          aria-disabled="true"
          title={own}
          onClick={() => (onError ? onError(own) : setError(own))}
        >
          {content("Fez pensar")}
        </button>
        {!onError && (
          <span role="status" className={styles.error}>
            {error}
          </span>
        )}
      </span>
    );
  }

  if (userId === null) {
    return (
      <Link href={loginPath(returnTo)} className={actionClass} title="Entre para reagir">
        {content("Me fez pensar")}
      </Link>
    );
  }

  async function toggle() {
    setPending(true);
    setError(undefined);
    if (!reaction.reactedByMe) {
      setPops((count) => count + 1);
    }
    const failure = await toggleReaction(contribution);
    setPending(false);
    if (failure) {
      setError(failure);
      onError?.(failure);
    } else {
      onSuccess?.();
    }
  }

  return (
    <span className={styles.wrapper}>
      <button
        type="button"
        className={actionClass}
        aria-pressed={reaction.reactedByMe}
        aria-disabled={pending}
        onClick={pending ? undefined : toggle}
      >
        {content("Me fez pensar")}
      </button>
      {!onError && (
        <span role="status" className={styles.error}>
          {error}
        </span>
      )}
    </span>
  );
}
