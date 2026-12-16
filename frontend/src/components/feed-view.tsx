import Link from "next/link";
import { getCurrentUser, getFeed, getLiveLabs } from "@/lib/api-server";
import type { FeedTab } from "@/lib/types";
import button from "./button.module.css";
import styles from "./feed-view.module.css";
import { LiveLabs } from "./live-labs";
import { QuestFeed } from "./quest-feed";
import { Stage } from "./stage";

type Props = { tab: FeedTab; notice?: string };

export async function FeedView({ tab, notice }: Props) {
  const [page, user, labs] = await Promise.all([getFeed(tab), getCurrentUser(), getLiveLabs()]);

  return (
    <div className={styles.home}>
      <h1 className="visually-hidden">{tab === "following" ? "Quests de quem você segue" : "Feed de quests"}</h1>
      <LiveLabs labs={labs} />
      <nav className={styles.tabs} aria-label="Feeds">
        <Link href="/" aria-current={tab === "for_you" ? "page" : undefined}>
          Para você
        </Link>
        <Link href="/seguindo" aria-current={tab === "following" ? "page" : undefined}>
          Seguindo
        </Link>
      </nav>
      {page.items.length === 0 ? (
        tab === "following" ? (
          <Stage
            art="what_if"
            title="Nada por aqui ainda"
            lead="Quando as pessoas que você segue criarem ou responderem quests, elas aparecem aqui."
          >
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
        )
      ) : (
        <QuestFeed
          key={`${tab}:${user?.id ?? "visitante"}`}
          firstPage={{ items: page.items.map((item) => item.quest), nextCursor: page.nextCursor }}
          userId={user?.id ?? null}
          initialDecks={Object.fromEntries(page.items.map((item) => [item.quest.id, { quest: item.quest, top: item.top }]))}
          notice={notice}
          feed={{ tab, reasons: Object.fromEntries(page.items.map((item) => [item.quest.id, item.reason])) }}
        />
      )}
    </div>
  );
}
