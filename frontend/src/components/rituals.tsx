import Link from "next/link";
import { plural } from "@/lib/format";
import { formatDay, formatWeek } from "@/lib/rituals";
import type { DailyQuestion, WeeklyAnswer } from "@/lib/types";
import { ANGLE_NAMES, LEVELS, TYPES } from "@/lib/vocabulary";
import { Avatar } from "./avatar";
import { Icon } from "./icons";
import styles from "./rituals.module.css";

export function DailyCard({ daily }: { daily: DailyQuestion }) {
  const { quest } = daily;
  return (
    <section className={styles.daily} aria-labelledby="pergunta-do-dia">
      <p className={styles.kicker}>
        <span className={styles.sun} aria-hidden="true" />
        Pergunta do dia · <span className={styles.day}>{formatDay(daily.day)}</span>
      </p>
      <h2 id="pergunta-do-dia" className={styles.question}>
        <Link href={`/quest/${quest.id}`}>{quest.title}</Link>
      </h2>
      <p className={styles.meta}>
        <span className={styles.type}>{TYPES[quest.type].name}</span>
        <span>
          por <Link href={`/u/${quest.author.username}`}>{quest.author.displayName}</Link>
        </span>
        <span>{plural(quest.answers, "resposta", "respostas")}</span>
        {quest.thinks > 0 && <span>{plural(quest.thinks, "me fez pensar", "me fez pensar")}</span>}
      </p>
      <div className={styles.actions}>
        <Link href={`/quest/${quest.id}`} className={styles.primary}>
          Pensar nesta pergunta
        </Link>
        <Link href="/rituais" className={styles.secondary}>
          Perguntas anteriores
        </Link>
      </div>
      <p className={styles.note}>{daily.chosen ? "Escolhida pela moderação" : "Sorteada entre as mais pensadas da semana"}</p>
    </section>
  );
}

export function WeeklyCard({ weekly, standalone = false }: { weekly: WeeklyAnswer; standalone?: boolean }) {
  const Heading = standalone ? "h3" : "h2";
  return (
    <section className={styles.weekly} aria-label={standalone ? undefined : "Resposta mais pensada da semana"}>
      {!standalone && (
        <p className={styles.trophy}>
          <Icon name="think" />
          A mais pensada da semana
        </p>
      )}
      <p className={styles.week}>{formatWeek(weekly.week)}</p>
      <Heading className={styles.about}>
        Em <Link href={`/quest/${weekly.questId}`}>{weekly.questTitle}</Link>
      </Heading>
      <blockquote className={styles.answer}>{weekly.excerpt}</blockquote>
      <p className={styles.by}>
        <Avatar name={weekly.author.displayName} src={weekly.author.avatar} size="small" />
        <span>
          <Link href={`/u/${weekly.author.username}`}>{weekly.author.displayName}</Link>
          <small>
            {LEVELS[weekly.depthLevel].name} · {ANGLE_NAMES[weekly.angle]}
          </small>
        </span>
        <span className={styles.count}>{plural(weekly.reactions, "pessoa pensou", "pessoas pensaram")}</span>
      </p>
      {!standalone && (
        <div className={styles.actions}>
          <Link href={`/quest/${weekly.questId}`} className={styles.secondary}>
            Ler a resposta inteira
          </Link>
          <Link href="/rituais?aba=semana" className={styles.secondary}>
            Semanas anteriores
          </Link>
        </div>
      )}
    </section>
  );
}
