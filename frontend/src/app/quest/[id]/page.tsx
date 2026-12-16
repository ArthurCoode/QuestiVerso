import type { Metadata } from "next";
import Link from "next/link";
import { notFound } from "next/navigation";
import button from "@/components/button.module.css";
import { QuestFeed } from "@/components/quest-feed";
import { Stage } from "@/components/stage";
import { getCurrentUser, getQuest, getQuestDeck, isQuestRemoved } from "@/lib/api-server";
import { slideOf } from "@/lib/feed";
import { oneOf } from "@/lib/params";
import { DEPTH_LEVELS } from "@/lib/types";

export async function generateMetadata({ params }: PageProps<"/quest/[id]">): Promise<Metadata> {
  const quest = await getQuest((await params).id);
  if (!quest) {
    return { title: "Quest não encontrada" };
  }
  const description = (quest.context ?? "Veja as respostas em quatro níveis de profundidade, da Superfície ao Abismo.").slice(0, 160);
  return { title: quest.title, description, openGraph: { title: quest.title, description, type: "article" } };
}

export default async function QuestPage({ params, searchParams }: PageProps<"/quest/[id]">) {
  const { id } = await params;
  const [deck, user] = await Promise.all([getQuestDeck(id), getCurrentUser()]);
  if (!deck) {
    if (user && (await isQuestRemoved(id))) {
      return (
        <Stage art="what_breaks" title="Quest removida" lead="Esta quest foi removida pela moderação e só você vê este aviso.">
          <p>Se achar que foi um engano, fale com a equipe do QuestiVerso.</p>
          <Link href="/" className={`${button.button} ${button.primary}`}>
            Voltar ao início
          </Link>
        </Stage>
      );
    }
    notFound();
  }
  const level = oneOf(DEPTH_LEVELS, (await searchParams).nivel);

  return (
    <QuestFeed
      key={`${deck.quest.id}:${level}:${user?.id}`}
      firstPage={{ items: [deck.quest], nextCursor: null }}
      userId={user?.id ?? null}
      initialDecks={{ [deck.quest.id]: deck }}
      single={{ initialSlide: level ? slideOf(level) : 0 }}
    />
  );
}
