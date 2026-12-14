"use client";

import Link from "next/link";
import { useState } from "react";
import { apiSend } from "@/lib/api-client";
import { ApiError } from "@/lib/api-error";
import { loginPath } from "@/lib/params";
import type { Contribution, Reaction } from "@/lib/types";
import styles from "./think-button.module.css";

type Props = { contribution: Contribution; userId: string | null; returnTo: string };

export function ThinkButton({ contribution, userId, returnTo }: Props) {
  const [reaction, setReaction] = useState<Reaction>({
    thinkCount: contribution.thinkCount,
    reactedByMe: contribution.reactedByMe,
  });
  const [pending, setPending] = useState(false);
  const [error, setError] = useState<string>();

  const count = <span className={styles.count}>{reaction.thinkCount}</span>;

  if (userId === contribution.author.id) {
    return (
      <p className={styles.static}>
        Fez pensar {count}
      </p>
    );
  }

  if (userId === null) {
    return (
      <Link href={loginPath(returnTo)} className={styles.think} title="Entre para reagir">
        Me fez pensar {count}
      </Link>
    );
  }

  async function toggle() {
    const previous = reaction;
    const reacting = !previous.reactedByMe;
    setPending(true);
    setError(undefined);
    setReaction({ thinkCount: previous.thinkCount + (reacting ? 1 : -1), reactedByMe: reacting });
    try {
      setReaction(await apiSend<Reaction>(reacting ? "PUT" : "DELETE", `/api/contributions/${contribution.id}/reaction`));
    } catch (cause) {
      setReaction(previous);
      setError(cause instanceof ApiError ? cause.message : "Não foi possível reagir.");
    } finally {
      setPending(false);
    }
  }

  return (
    <div className={styles.wrapper}>
      <button
        type="button"
        className={styles.think}
        aria-pressed={reaction.reactedByMe}
        aria-disabled={pending}
        onClick={pending ? undefined : toggle}
      >
        Me fez pensar {count}
      </button>
      <span role="status" className={styles.error}>
        {error}
      </span>
    </div>
  );
}
