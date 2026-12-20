"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useState } from "react";
import { apiSend } from "@/lib/api-client";
import { ApiError } from "@/lib/api-error";
import styles from "./notifications.module.css";

type Props = { initial: boolean; locked: boolean };

export function PrivateProfileSetting({ initial, locked }: Props) {
  const router = useRouter();
  const [on, setOn] = useState(initial);
  const [pending, setPending] = useState(false);
  const [status, setStatus] = useState("");

  async function change(next: boolean) {
    setOn(next);
    setPending(true);
    setStatus("");
    try {
      await apiSend("PUT", "/api/me/privacy", { privateProfile: next });
      setStatus(next ? "Perfil privado. Novos seguidores precisam da sua aprovação." : "Perfil aberto. Os pedidos que esperavam foram aceitos.");
      router.refresh();
    } catch (error) {
      setOn(!next);
      setStatus(error instanceof ApiError ? error.message : "Não foi possível salvar agora.");
    } finally {
      setPending(false);
    }
  }

  return (
    <fieldset className={styles.settings}>
      <legend>
        Com o perfil privado, só quem você aceitar vê suas quests, suas respostas e suas listas de seguidores. Suas respostas em quests de
        outras pessoas continuam visíveis para quem vê aquela quest.
      </legend>
      <label className={styles.toggle}>
        <span>Perfil privado</span>
        <input type="checkbox" role="switch" checked={on} disabled={pending || locked} onChange={(event) => change(event.currentTarget.checked)} />
      </label>
      {locked && <p className={styles.status}>Contas de menores de 18 anos ficam sempre privadas.</p>}
      {on && <Link href="/pedidos">Ver pedidos para seguir</Link>}
      <p role="status" className={styles.status}>
        {status}
      </p>
    </fieldset>
  );
}
