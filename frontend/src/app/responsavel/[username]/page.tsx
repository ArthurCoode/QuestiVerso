import type { Metadata } from "next";
import Link from "next/link";
import { notFound, redirect } from "next/navigation";
import { Avatar } from "@/components/avatar";
import { EraseMinor, GuardianControls, GuardianPeople, SuspendSwitch } from "@/components/guardian-panel";
import styles from "@/components/guardian.module.css";
import { Icon } from "@/components/icons";
import { getCurrentUser, getGuardedMinor } from "@/lib/api-server";
import { formatDate, timeAgo } from "@/lib/format";
import { describeEvent, minutesLabel } from "@/lib/guardian";
import { loginPath } from "@/lib/params";
import page from "../../configuracoes/configuracoes.module.css";

export const metadata: Metadata = { title: "Painel do responsável", robots: { index: false } };

const WEEKDAY = new Intl.DateTimeFormat("pt-BR", { weekday: "short", timeZone: "UTC" });

function weekdayOf(day: string): string {
  return WEEKDAY.format(new Date(`${day}T12:00:00Z`)).replace(".", "");
}

function isoOf(value: string | number): string {
  return new Date(value).toISOString();
}

export default async function GuardedMinorPage({ params }: PageProps<"/responsavel/[username]">) {
  const { username } = await params;
  const user = await getCurrentUser();
  if (!user) {
    redirect(loginPath(`/responsavel/${username}`));
  }
  const detail = await getGuardedMinor(username);
  if (!detail) {
    notFound();
  }
  const { minor, activity, requests, followers, week, history } = detail;
  const highest = Math.max(30, ...week.map((day) => day.minutes));
  const name = minor.displayName;

  return (
    <div className={page.page}>
      <header className={page.bar}>
        <Link href="/responsavel" className={page.icon} aria-label="Voltar ao painel">
          <Icon name="back" />
        </Link>
        <h1>{name}</h1>
      </header>

      <section className={page.section} aria-labelledby="resumo-titulo">
        <h2 id="resumo-titulo">Resumo</h2>
        <div className={styles.row}>
          <Avatar name={name} src={minor.avatar} size="large" />
          <span>
            <b>{name}</b>
            <small>
              @{minor.username} · {minor.age} anos · acompanha desde {formatDate(minor.linkedAt)}
            </small>
          </span>
          {minor.suspended && <em className={styles.paused}>Pausada</em>}
        </div>
        <div className={styles.cards}>
          <p className={styles.card}>
            <b>{minutesLabel(minor.usedMinutesToday)}</b>
            <span>{minor.controls.dailyMinutes ? `hoje, de ${minutesLabel(minor.controls.dailyMinutes)}` : "hoje"}</span>
          </p>
          <p className={styles.card}>
            <b>{minor.questsThisWeek}</b>
            <span>quests na semana</span>
          </p>
          <p className={styles.card}>
            <b>{minor.answersThisWeek}</b>
            <span>respostas na semana</span>
          </p>
          <p className={styles.card}>
            <b>{minor.followers}</b>
            <span>seguidores</span>
          </p>
          <p className={styles.card} data-alert={minor.reportsThisMonth > 0 ? "" : undefined}>
            <b>{minor.reportsThisMonth}</b>
            <span>denúncias no mês</span>
          </p>
        </div>
      </section>

      <section className={page.section} aria-labelledby="semana-titulo">
        <h2 id="semana-titulo">Tempo nos últimos 7 dias</h2>
        <ol className={styles.week}>
          {week.map((day) => (
            <li key={day.day} aria-label={`${weekdayOf(day.day)}: ${minutesLabel(day.minutes)}`}>
              <span className={styles.bar} style={{ height: `${Math.round((day.minutes / highest) * 100)}%` }} />
              <small>{weekdayOf(day.day)}</small>
            </li>
          ))}
        </ol>
      </section>

      <section className={page.section} aria-labelledby="limites-titulo">
        <h2 id="limites-titulo">Limites</h2>
        <GuardianControls username={minor.username} initial={minor.controls} />
      </section>

      <section className={page.section} aria-labelledby="pedidos-titulo">
        <h2 id="pedidos-titulo">Pedidos para seguir</h2>
        {minor.controls.approveFollowers ? (
          <GuardianPeople username={minor.username} people={requests} kind="requests" />
        ) : (
          <p className={page.soft}>{name} aprova os próprios seguidores. Ligue “Eu aprovo novos seguidores” em Limites para decidir por aqui.</p>
        )}
      </section>

      <section className={page.section} aria-labelledby="seguidores-titulo">
        <h2 id="seguidores-titulo">Quem segue {name}</h2>
        <GuardianPeople username={minor.username} people={followers} kind="followers" />
      </section>

      <section className={page.section} aria-labelledby="atividade-titulo">
        <h2 id="atividade-titulo">O que {name} publicou</h2>
        {activity.length === 0 ? (
          <p className={styles.empty}>Nada publicado ainda.</p>
        ) : (
          <ul className={styles.list}>
            {activity.map((item) => (
              <li key={`${item.kind}-${item.id}`} className={styles.row}>
                <Icon name={item.kind === "quest" ? "ask" : "chat"} />
                <span>
                  <Link href={`/quest/${item.questId}`}>{item.title}</Link>
                  <small>
                    {item.kind === "quest" ? "Quest" : "Resposta"} · {timeAgo(item.at)}
                  </small>
                </span>
              </li>
            ))}
          </ul>
        )}
      </section>

      <section className={page.section} aria-labelledby="conta-titulo">
        <h2 id="conta-titulo">Conta</h2>
        <SuspendSwitch username={minor.username} suspended={minor.suspended} name={name} />
        <EraseMinor username={minor.username} name={name} />
      </section>

      <section className={page.section} aria-labelledby="historico-titulo">
        <h2 id="historico-titulo">Histórico do consentimento</h2>
        <ol className={styles.timeline}>
          {history.map((event, index) => (
            <li key={index}>
              <span>{describeEvent(event.kind)}</span>
              <small>
                {formatDate(isoOf(event.at))}
                {event.actor ? ` · @${event.actor}` : ""}
              </small>
            </li>
          ))}
        </ol>
      </section>
    </div>
  );
}
