import Link from "next/link";
import button from "@/components/button.module.css";
import { QuestFeed } from "@/components/quest-feed";
import { Stage } from "@/components/stage";
import { getCurrentUser, getQuestDeck, getQuests } from "@/lib/api-server";

const NOTICES: Record<string, string> = { "quest-apagada": "Quest apagada" };

export default async function HomePage({ searchParams }: PageProps<"/">) {
  const aviso = (await searchParams).aviso;
  const notice = typeof aviso === "string" && Object.hasOwn(NOTICES, aviso) ? NOTICES[aviso] : undefined;
  const [firstPage, user] = await Promise.all([getQuests(), getCurrentUser()]);
  const first = firstPage.items[0];

  if (!first) {
    return (
      <Stage art="how_why" title="Nenhuma quest por aqui ainda" lead="Toda conversa boa começa com uma pergunta. A primeira pode ser a sua.">
        <Link href="/nova" className={`${button.button} ${button.primary}`}>
          Criar a primeira quest
        </Link>
      </Stage>
    );
  }

  const deck = await getQuestDeck(first.id).catch(() => null);

  return (
    <>
      <h1 className="visually-hidden">Feed de quests</h1>
      <QuestFeed
        key={user?.id ?? "visitante"}
        firstPage={firstPage}
        userId={user?.id ?? null}
        initialDecks={deck ? { [first.id]: deck } : undefined}
        notice={notice}
      />
    </>
  );
}
