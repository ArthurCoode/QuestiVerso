"use client";

import Link from "next/link";
import { useState } from "react";
import { apiSend } from "@/lib/api-client";
import { ApiError } from "@/lib/api-error";
import { loginPath } from "@/lib/params";
import type { Follow } from "@/lib/types";
import button from "./button.module.css";

type State = "none" | "requested" | "following";

type Props = {
  username: string;
  displayName: string;
  followedByMe: boolean;
  requestedByMe?: boolean;
  signedIn: boolean;
  returnTo: string;
  compact?: boolean;
  onChange?: (follow: Follow) => void;
  onError?: (message: string) => void;
};

const LABELS: Record<State, string> = { none: "Seguir", requested: "Solicitado", following: "Seguindo" };

export function FollowButton({ username, displayName, followedByMe, requestedByMe = false, signedIn, returnTo, compact, onChange, onError }: Props) {
  const [state, setState] = useState<State>(followedByMe ? "following" : requestedByMe ? "requested" : "none");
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
    const previous = state;
    const follow = state === "none";
    setState(follow ? "following" : "none");
    setPending(true);
    try {
      const result = await apiSend<Follow>(follow ? "PUT" : "DELETE", `/api/users/${encodeURIComponent(username)}/follow`);
      setState(result.followedByMe ? "following" : result.requestedByMe ? "requested" : "none");
      onChange?.(result);
    } catch (error) {
      setState(previous);
      onError?.(error instanceof ApiError ? error.message : "Não foi possível atualizar agora.");
    } finally {
      setPending(false);
    }
  }

  const label = state === "requested" ? `Cancelar pedido para seguir ${displayName}` : `${LABELS[state]} ${displayName}`;

  return (
    <button
      type="button"
      className={`${button.button} ${state === "none" ? button.primary : button.quiet} ${size}`}
      aria-pressed={state !== "none"}
      aria-label={label}
      title={state === "requested" ? "Aguardando a pessoa aceitar. Toque para cancelar o pedido." : undefined}
      onClick={toggle}
      disabled={pending}
    >
      {LABELS[state]}
    </button>
  );
}
