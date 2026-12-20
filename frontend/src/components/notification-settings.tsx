"use client";

import { useState } from "react";
import { apiSend } from "@/lib/api-client";
import { ApiError } from "@/lib/api-error";
import { MUTABLE_NOTIFICATIONS, type MutableNotification } from "@/lib/types";
import styles from "./notifications.module.css";

const LABELS: Record<MutableNotification, string> = {
  new_contribution: "Respostas nas suas quests",
  reaction: "Quando sua resposta fizer alguém pensar",
  new_follower: "Novos seguidores",
  new_link: "Buracos de minhoca ligados às suas quests",
  lab_scheduled: "Laboratórios agendados por quem você segue",
  lab_starting: "Laboratórios começando ao vivo",
  follow_request: "Pedidos para seguir seu perfil privado",
};

export function NotificationSettings({ muted: initial }: { muted: MutableNotification[] }) {
  const [muted, setMuted] = useState(initial);
  const [status, setStatus] = useState("");

  async function toggle(type: MutableNotification, on: boolean) {
    const previous = muted;
    const next = on ? muted.filter((item) => item !== type) : [...muted, type];
    setMuted(next);
    setStatus("");
    try {
      await apiSend("PUT", "/api/me/notifications/settings", { muted: next });
      setStatus("Preferências salvas.");
    } catch (error) {
      setMuted(previous);
      setStatus(error instanceof ApiError ? error.message : "Não foi possível salvar agora.");
    }
  }

  return (
    <fieldset className={styles.settings}>
      <legend>Escolha o que aparece no sino. Avisos da moderação sempre chegam.</legend>
      {MUTABLE_NOTIFICATIONS.map((type) => (
        <label key={type} className={styles.toggle}>
          <span>{LABELS[type]}</span>
          <input type="checkbox" role="switch" checked={!muted.includes(type)} onChange={(event) => toggle(type, event.currentTarget.checked)} />
        </label>
      ))}
      <p role="status" className={styles.status}>
        {status}
      </p>
    </fieldset>
  );
}
