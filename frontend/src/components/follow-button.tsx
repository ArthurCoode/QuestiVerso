"use client";

import Link from "next/link";
import { useState } from "react";
import { apiSend } from "@/lib/api-client";
import { ApiError } from "@/lib/api-error";
import { loginPath } from "@/lib/params";
import type { Follow } from "@/lib/types";
import button from "./button.module.css";

type Props = {
  username: string;
  displayName: string;
  followedByMe: boolean;
  signedIn: boolean;
  returnTo: string;
  compact?: boolean;
  onChange?: (follow: Follow) => void;
  onError?: (message: string) => void;
};

export function FollowButton({ username, displayName, followedByMe, signedIn, returnTo, compact, onChange, onError }: Props) {
  const [following, setFollowing] = useState(followedByMe);
  const [pending, setPending] = useState(false);
  const size = compact ? button.small : "";

  if (!signedIn) {
    return (
      <Link href={loginPath(returnTo)} className={`${button.button} ${button.primary} ${size}`}>
        Seguir
      </Link>
    );
  }

  async function toggle() {
    const next = !following;
    setFollowing(next);
    setPending(true);
    try {
      const result = await apiSend<Follow>(next ? "PUT" : "DELETE", `/api/users/${encodeURIComponent(username)}/follow`);
      setFollowing(result.followedByMe);
      onChange?.(result);
    } catch (error) {
      setFollowing(!next);
      onError?.(error instanceof ApiError ? error.message : "Não foi possível atualizar agora.");
    } finally {
      setPending(false);
    }
  }

  return (
    <button
      type="button"
      className={`${button.button} ${following ? button.quiet : button.primary} ${size}`}
      aria-pressed={following}
      aria-label={`${following ? "Seguindo" : "Seguir"} ${displayName}`}
      onClick={toggle}
      disabled={pending}
    >
      {following ? "Seguindo" : "Seguir"}
    </button>
  );
}
