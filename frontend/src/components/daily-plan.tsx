"use client";

import Link from "next/link";
import { useState, type FormEvent } from "react";
import { apiSend } from "@/lib/api-client";
import { ApiError } from "@/lib/api-error";
import { formatDay, formatDayTitle, questIdFrom } from "@/lib/rituals";
import type { PlannedDay } from "@/lib/types";
import button from "./button.module.css";
import styles from "./moderation.module.css";

export function DailyPlan({ days, onDone }: { days: PlannedDay[]; onDone: (text: string) => void }) {
  return (
    <div className={styles.plan}>
      <p className={styles.planHint}>
        Escolha a Pergunta do dia de hoje e dos próximos dias. Sem escolha, ela é sorteada entre as quests mais pensadas da semana.
      </p>
      <ol aria-label="Próximos dias">
        {days.map((day) => (
          <li key={day.day}>
            <DayRow day={day} onDone={onDone} />
          </li>
        ))}
      </ol>
    </div>
  );
}

function DayRow({ day, onDone }: { day: PlannedDay; onDone: (text: string) => void }) {
  const [value, setValue] = useState("");
  const [error, setError] = useState("");
  const [pending, setPending] = useState(false);
  const label = formatDay(day.day);

  async function choose(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    const questId = questIdFrom(value);
    if (!questId) {
      setError("Cole o link ou o código da quest");
      return;
    }
    await send(() => apiSend("PUT", `/api/mod/daily/${day.day}`, { questId }), `Pergunta de ${label} escolhida`);
  }

  async function send(action: () => Promise<unknown>, text: string) {
    setPending(true);
    setError("");
    try {
      await action();
      setValue("");
      onDone(text);
    } catch (failure) {
      setError(failure instanceof ApiError ? failure.message : "Não foi possível salvar agora.");
    } finally {
      setPending(false);
    }
  }

  return (
    <section className={styles.planDay} aria-label={label}>
      <h2>{formatDayTitle(day.day)}</h2>
      {day.quest ? (
        <p className={styles.planQuest}>
          <Link href={`/quest/${day.quest.id}`}>{day.quest.title}</Link>
          <small>{day.chosen ? "Escolhida pela moderação" : "Sorteada"}</small>
        </p>
      ) : (
        <p className={styles.planQuest}>
          <small>Sorteio automático</small>
        </p>
      )}
      <form onSubmit={choose} className={styles.planForm} noValidate>
        <input
          aria-label={`Link da quest para ${label}`}
          value={value}
          onChange={(event) => setValue(event.target.value)}
          placeholder="Link da quest"
          autoComplete="off"
          spellCheck={false}
          aria-invalid={error ? true : undefined}
        />
        <button type="submit" className={`${button.button} ${button.primary} ${button.small}`} disabled={pending}>
          Escolher
        </button>
        {day.chosen && (
          <button
            type="button"
            className={`${button.button} ${button.plain} ${button.small}`}
            disabled={pending}
            onClick={() => send(() => apiSend("DELETE", `/api/mod/daily/${day.day}`), `${label} volta para o sorteio`)}
          >
            Voltar ao sorteio
          </button>
        )}
      </form>
      <p role="alert" className={styles.planError}>
        {error}
      </p>
    </section>
  );
}
