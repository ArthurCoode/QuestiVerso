import type { Metadata } from "next";
import { notFound } from "next/navigation";
import { QuestFeed } from "@/components/quest-feed";
import { getCurrentUser, getQuest, getQuestDeck } from "@/lib/api-server";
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
  const [deck, user] = await Promise.all([getQuestDeck((await params).id), getCurrentUser()]);
  if (!deck) {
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
