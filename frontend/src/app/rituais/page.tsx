import type { Metadata } from "next";
import Link from "next/link";
import { DailyCard, WeeklyCard } from "@/components/rituals";
import styles from "@/components/rituals-page.module.css";
import { getDailyArchive, getRituals, getWeeklyArchive } from "@/lib/api-server";
import { plural } from "@/lib/format";
import { formatDayTitle } from "@/lib/rituals";
import { SHARE_IMAGE } from "@/lib/site";
import { TYPES } from "@/lib/vocabulary";

export const metadata: Metadata = {
  title: "Rituais",
  description: "A Pergunta do dia e a Resposta mais pensada da semana no QuestiVerso, com todas as edições anteriores.",
  alternates: { canonical: "/rituais" },
  openGraph: { url: "/rituais", title: "Rituais do QuestiVerso", images: [SHARE_IMAGE] },
};

export default async function RitualsPage({ searchParams }: PageProps<"/rituais">) {
  const week = (await searchParams).aba === "semana";
  const [today, daily, weekly] = await Promise.all([getRituals(), week ? Promise.resolve([]) : getDailyArchive(), week ? getWeeklyArchive() : Promise.resolve([])]);

  return (
    <div className={styles.page}>
      <header className={styles.head}>
        <h1>Rituais</h1>
        <p>Uma pergunta para pensar todo dia e, toda segunda-feira, a resposta que mais fez a comunidade pensar.</p>
      </header>
      <nav className={styles.tabs} aria-label="Rituais">
        <Link href="/rituais" aria-current={week ? undefined : "page"}>
          Pergunta do dia
        </Link>
        <Link href="/rituais?aba=semana" aria-current={week ? "page" : undefined}>
          Mais pensadas da semana
        </Link>
      </nav>

      {week ? (
        <>
          {weekly.length === 0 ? (
            <p className={styles.empty}>Ainda não houve uma semana com respostas marcadas como “Me fez pensar”.</p>
          ) : (
            <ol className={styles.list} aria-label="Semanas anteriores">
              {weekly.map((item) => (
                <li key={item.week}>
                  <WeeklyCard weekly={item} standalone />
                </li>
              ))}
            </ol>
          )}
        </>
      ) : (
        <>
          {today.daily && <DailyCard daily={today.daily} archive />}
          <h2 className={styles.section}>Dias anteriores</h2>
          {daily.length === 0 ? (
            <p className={styles.empty}>Ainda não há perguntas de dias anteriores. Cada pergunta do dia entra aqui quando o dia acaba.</p>
          ) : (
            <ol className={styles.days} aria-label="Perguntas anteriores">
              {daily.map((item) => (
                <li key={item.day}>
                  <Link href={`/quest/${item.quest.id}`} className={styles.dayLink}>
                    <small>{formatDayTitle(item.day)}</small>
                    <span>{item.quest.title}</span>
                    <small>
                      {TYPES[item.quest.type].name} · {plural(item.quest.answers, "resposta", "respostas")}
                    </small>
                  </Link>
                </li>
              ))}
            </ol>
          )}
        </>
      )}
    </div>
  );
}
