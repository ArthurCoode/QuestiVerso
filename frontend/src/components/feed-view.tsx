import { cookies } from "next/headers";
import Link from "next/link";
import { getAreas, getCurrentUser, getFeed, getLiveLabs } from "@/lib/api-server";
import { OPENING_COOKIE } from "@/lib/opening";
import type { FeedTab } from "@/lib/types";
import { Avatar } from "./avatar";
import { BrandMark } from "./brand-mark";
import button from "./button.module.css";
import styles from "./feed-view.module.css";
import { LiveLabs } from "./live-labs";
import { Opening } from "./opening";
import { Stage } from "./stage";
import { Timeline } from "./timeline";

type Props = { tab: FeedTab; notice?: string };

export async function FeedView({ tab, notice }: Props) {
  const [page, user, labs, areas, jar] = await Promise.all([getFeed(tab), getCurrentUser(), getLiveLabs(), getAreas(), cookies()]);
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
          <Link href="/" className={styles.logo} aria-label="QuestiVerso, início">
            <BrandMark className={styles.mark} />
            <span>
              questi<strong>verso</strong>
            </span>
          </Link>
          <h1 className="visually-hidden">{tab === "following" ? "Quests de quem você segue" : "Feed de quests"}</h1>
          <nav className={styles.tabs} aria-label="Feeds">
            <Link href="/" aria-current={tab === "for_you" ? "page" : undefined}>
              Para você
            </Link>
            <Link href="/seguindo" aria-current={tab === "following" ? "page" : undefined}>
              Seguindo
            </Link>
          </nav>
        </header>
        <div className={styles.live} data-opening-rise="">
          <LiveLabs labs={labs} />
        </div>
        <Timeline
          key={`${tab}:${user?.id ?? "visitante"}`}
          source={{ kind: "feed", tab }}
          firstPage={{ items: page.items, nextCursor: page.nextCursor }}
          userId={user?.id ?? null}
          notice={notice}
          empty={empty}
        />
      </div>
      <aside className={styles.side} aria-label="Ao lado do feed">
        {labs.length > 0 && (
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
        )}
        <section className={styles.box} aria-labelledby="areas">
          <h2 id="areas">Áreas para explorar</h2>
          <ul className={styles.areas}>
            {areas.map((area) => (
              <li key={area.slug}>
                <Link href={`/explorar?area=${area.slug}`}>{area.name}</Link>
              </li>
            ))}
          </ul>
        </section>
      </aside>
    </div>
  );
}
