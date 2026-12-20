import { cookies } from "next/headers";
import Link from "next/link";
import { getAreas, getCurrentUser, getFeed, getLiveLabs, getReplays, getRituals } from "@/lib/api-server";
import { shortName } from "@/lib/card";
import { daySeed } from "@/lib/feed-breaks";
import { OPENING_COOKIE } from "@/lib/opening";
import type { FeedTab } from "@/lib/types";
import { Avatar } from "./avatar";
import { BrandMark } from "./brand-mark";
import button from "./button.module.css";
import styles from "./feed-view.module.css";
import { Icon } from "./icons";
import { LiveLabs } from "./live-labs";
import { Opening } from "./opening";
import { DailyCard } from "./rituals";
import { Stage } from "./stage";
import { Timeline } from "./timeline";

type Props = { tab: FeedTab; notice?: string };

export async function FeedView({ tab, notice }: Props) {
  const [page, user, labs, replays, areas, rituals, jar] = await Promise.all([
    getFeed(tab),
    getCurrentUser(),
    getLiveLabs(),
    getReplays(),
    getAreas(),
    tab === "for_you" ? getRituals() : Promise.resolve({ daily: null, weekly: null }),
    cookies(),
  ]);
  const opening = !jar.has(OPENING_COOKIE);

  const empty =
    tab === "following" ? (
      <Stage art="what_if" title="Nada por aqui ainda" lead="Quando as pessoas que você segue criarem ou responderem quests, elas aparecem aqui.">
        <Link href="/explorar" className={`${button.button} ${button.primary}`}>
          Encontrar pessoas no Explorar
        </Link>
      </Stage>
    ) : (
      <Stage art="how_why" title="Nenhuma quest por aqui ainda" lead="Toda conversa boa começa com uma pergunta. A primeira pode ser a sua.">
        <Link href="/nova" className={`${button.button} ${button.primary}`}>
          Criar a primeira quest
        </Link>
      </Stage>
    );

  return (
    <div className={styles.home}>
      {opening && <Opening />}
      <div className={styles.column}>
        <header className={styles.top} data-opening-rise="">
          <div className={styles.bar}>
            <Link href="/" className={styles.logo} aria-label="QuestiVerso, início">
              <BrandMark className={styles.mark} />
              <span>
                questi<strong>verso</strong>
              </span>
            </Link>
            <Link href="/explorar" className={styles.search} aria-label="Buscar no Explorar">
              <Icon name="search" />
            </Link>
          </div>
          <h1 className="visually-hidden">{tab === "following" ? "Quests de quem você segue" : "Feed de quests"}</h1>
          <div className={styles.stories}>
            <LiveLabs labs={labs} />
            {areas.length > 0 && (
              <nav aria-label="Áreas">
                <ul>
                  {areas.map((area) => (
                    <li key={area.slug}>
                      <Link href={`/explorar?area=${area.slug}`} className={styles.story}>
                        <span className={styles.bubble} aria-hidden="true">
                          {shortName(area.name)}
                        </span>
                        <span className={styles.storyName}>{area.name}</span>
                      </Link>
                    </li>
                  ))}
                </ul>
              </nav>
            )}
          </div>
        </header>
        <nav className={styles.tabs} aria-label="Feeds" data-opening-rise="">
          <Link href="/" aria-current={tab === "for_you" ? "page" : undefined}>
            Para você
          </Link>
          <Link href="/seguindo" aria-current={tab === "following" ? "page" : undefined}>
            Seguindo
          </Link>
        </nav>
        {rituals.daily && <DailyCard daily={rituals.daily} />}
        <Timeline
          key={`${tab}:${user?.id ?? "visitante"}`}
          source={{ kind: "feed", tab }}
          firstPage={{ items: page.items, nextCursor: page.nextCursor }}
          userId={user?.id ?? null}
          notice={notice}
          empty={empty}
          breaks={{ seed: daySeed(), labs, replays, areas, weekly: rituals.weekly }}
        />
      </div>
      {labs.length > 0 && (
        <aside className={styles.side} aria-label="Ao lado do feed">
          <section className={styles.box} aria-labelledby="ao-vivo">
            <h2 id="ao-vivo">Ao vivo agora</h2>
            <ul>
              {labs.slice(0, 5).map((lab) => (
                <li key={lab.id}>
                  <Link href={`/lab/${lab.id}`} className={styles.liveLab}>
                    <Avatar name={lab.host.displayName} src={lab.host.avatar} />
                    <span>
                      {lab.title ?? lab.quest.title}
                      <small>
                        {lab.host.displayName} · {lab.people.length} {lab.people.length === 1 ? "pessoa" : "pessoas"}
                      </small>
                    </span>
                  </Link>
                </li>
              ))}
            </ul>
          </section>
        </aside>
      )}
    </div>
  );
}
