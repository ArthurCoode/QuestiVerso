"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useEffect, useState } from "react";
import { apiSend } from "@/lib/api-client";
import { ApiError } from "@/lib/api-error";
import { calendarFile } from "@/lib/calendar";
import { plural } from "@/lib/format";
import { loginPath } from "@/lib/params";
import { formatWhen, untilText } from "@/lib/schedule";
import type { CurrentUser, Lab } from "@/lib/types";
import { LAB_TYPES } from "@/lib/vocabulary";
import { Avatar } from "./avatar";
import button from "./button.module.css";
import { ConfirmDialog } from "./confirm-dialog";
import { Icon } from "./icons";
import { LabHeader } from "./lab-header";
import lab from "./lab.module.css";
import styles from "./scheduled-lab.module.css";

export function ScheduledLab({ lab: initial, user }: { lab: Lab; user: CurrentUser | null }) {
  const router = useRouter();
  const [current, setCurrent] = useState(initial);
  const [now, setNow] = useState<number | null>(null);
  const [pending, setPending] = useState(false);
  const [message, setMessage] = useState("");
  const [canceling, setCanceling] = useState(false);
  const host = user?.id === current.host.id;
  const canceled = current.status === "canceled";
  const at = current.scheduledFor ?? "";

  useEffect(() => {
    const tick = () => setNow(Date.now());
    tick();
    const timer = setInterval(tick, 30_000);
    return () => clearInterval(timer);
  }, []);

  async function run(action: () => Promise<Lab>, after?: (lab: Lab) => void) {
    setPending(true);
    setMessage("");
    try {
      const next = await action();
      setCurrent(next);
      after?.(next);
    } catch (error) {
      setMessage(error instanceof ApiError ? error.message : "Não foi possível agora. Tente de novo.");
    } finally {
      setPending(false);
    }
  }

  function start() {
    return run(
      () => apiSend<Lab>("POST", `/api/labs/${current.id}/start`, {}),
      () => router.refresh(),
    );
  }

  function toggleReminder() {
    return run(() => apiSend<Lab>(current.reminded ? "DELETE" : "PUT", `/api/labs/${current.id}/reminder`));
  }

  async function cancel(): Promise<string | null> {
    try {
      setCurrent(await apiSend<Lab>("POST", `/api/labs/${current.id}/cancel`, {}));
      setCanceling(false);
      return null;
    } catch (error) {
      return error instanceof ApiError ? error.message : "Não foi possível cancelar agora.";
    }
  }

  function download() {
    const url = `${window.location.origin}/lab/${current.id}`;
    const file = new Blob([calendarFile({ id: current.id, title: current.title ?? current.quest.title, start: at, url })], { type: "text/calendar" });
    const link = document.createElement("a");
    link.href = URL.createObjectURL(file);
    link.download = "laboratorio-questiverso.ics";
    link.click();
    URL.revokeObjectURL(link.href);
  }

  const due = now !== null && new Date(at).getTime() <= now;

  return (
    <div className={lab.lab}>
      <LabHeader lab={current} state={canceled ? "canceled" : "scheduled"} />
      <section className={styles.card} aria-labelledby="agenda-titulo" data-canceled={canceled ? "" : undefined}>
        <p className={styles.kind}>
          <Icon name="lab" />
          {LAB_TYPES[current.type].name}
        </p>
        <h2 id="agenda-titulo" className={styles.when}>
          <time dateTime={at}>{formatWhen(at)}</time>
        </h2>
        <p className={styles.until} aria-live="polite">
          {canceled ? "Este laboratório foi cancelado." : now === null ? " " : due ? (host ? "Chegou a hora. Abra a sala quando estiver pronto." : "Na hora marcada. Esperando quem agendou abrir a sala.") : untilText(at, now)}
        </p>
        <p className={styles.host}>
          <Avatar name={current.host.displayName} src={current.host.avatar} size="small" />
          <span>
            Com <Link href={`/u/${current.host.username}`}>{current.host.displayName}</Link>
            {current.reminders > 0 && ` · ${plural(current.reminders, "pessoa pediu", "pessoas pediram")} para ser avisada${current.reminders === 1 ? "" : "s"}`}
          </span>
        </p>

        {!canceled && (
          <div className={styles.actions}>
            {host ? (
              <>
                <button type="button" className={`${button.button} ${button.primary}`} onClick={start} disabled={pending}>
                  {pending ? "Abrindo..." : "Abrir a sala agora"}
                </button>
                <button type="button" className={`${button.button} ${button.plain}`} onClick={() => setCanceling(true)} disabled={pending}>
                  Cancelar agendamento
                </button>
              </>
            ) : user ? (
              <button
                type="button"
                className={`${button.button} ${current.reminded ? button.quiet : button.primary}`}
                aria-pressed={current.reminded}
                onClick={toggleReminder}
                disabled={pending}
              >
                <Icon name="bell" />
                {current.reminded ? "Você será avisado" : "Me avise quando começar"}
              </button>
            ) : (
              <Link href={loginPath(`/lab/${current.id}`)} className={`${button.button} ${button.primary}`}>
                Entrar para ser avisado
              </Link>
            )}
            <button type="button" className={`${button.button} ${button.quiet}`} onClick={download}>
              Adicionar à agenda
            </button>
          </div>
        )}
        {canceled && (
          <div className={styles.actions}>
            <Link href={`/quest/${current.quest.id}`} className={`${button.button} ${button.quiet}`}>
              Voltar para a quest
            </Link>
          </div>
        )}
        <p role="status" className={styles.message}>
          {message}
        </p>
      </section>
      <ConfirmDialog
        open={canceling}
        title="Cancelar este laboratório?"
        text="Ele sai da agenda e quem pediu para ser avisado não recebe mais o aviso."
        confirmLabel="Cancelar agendamento"
        pendingLabel="Cancelando..."
        onConfirm={cancel}
        onClose={() => setCanceling(false)}
      />
    </div>
  );
}
