import type { Metadata } from "next";
import Link from "next/link";
import { notFound } from "next/navigation";
import button from "@/components/button.module.css";
import { QuestDetail, type Tab } from "@/components/quest-detail";
import { Stage } from "@/components/stage";
import { JsonLd } from "@/components/json-ld";
import { getCurrentUser, getQuestDeck, isQuestPrivate, isQuestRemoved } from "@/lib/api-server";
import { bestOf } from "@/lib/card";
import { excerpt } from "@/lib/plain-text";
import { questGraph } from "@/lib/structured-data";
import { loginPath, oneOf } from "@/lib/params";
import { DEPTH_LEVELS } from "@/lib/types";
import { LEVELS, TYPES } from "@/lib/vocabulary";

export async function generateMetadata({ params }: PageProps<"/quest/[id]">): Promise<Metadata> {
  const deck = await getQuestDeck((await params).id);
  if (!deck) {
    return { title: "Quest não encontrada", robots: { index: false } };
  }
  const { quest } = deck;
  const best = bestOf(deck.top);
  const answers = Object.values(quest.contributionCounts).reduce((sum, count) => sum + count, 0);
  const description = best
    ? excerpt(`${best.author.displayName}, ${LEVELS[best.depthLevel].in}: ${best.body}`)
    : quest.context
      ? excerpt(quest.context)
      : `${TYPES[quest.type].name} sobre ${quest.areas.map((area) => area.name).join(", ")}. Responda em quatro níveis de profundidade, da Superfície ao Abismo.`;
  const title = answers > 0 ? `${quest.title} · ${answers} ${answers === 1 ? "resposta" : "respostas"}` : quest.title;
  const path = `/quest/${quest.id}`;
  return {
    title,
    description,
    alternates: { canonical: path },
    authors: [{ name: quest.author.displayName, url: `/u/${quest.author.username}` }],
    openGraph: {
      type: "article",
      url: path,
      title: quest.title,
      description,
      publishedTime: quest.createdAt,
      modifiedTime: quest.editedAt ?? undefined,
      section: quest.areas[0]?.name,
      tags: [TYPES[quest.type].name, ...quest.areas.map((area) => area.name)],
    },
    twitter: { card: "summary_large_image", title: quest.title, description },
  };
}

export default async function QuestPage({ params, searchParams }: PageProps<"/quest/[id]">) {
  const { id } = await params;
  const [deck, user] = await Promise.all([getQuestDeck(id), getCurrentUser()]);
  if (!deck) {
    if (await isQuestPrivate(id)) {
      return (
        <Stage art="paradox" title="Quest de um perfil privado" lead="Só quem segue a pessoa que criou esta quest pode ver as perguntas e respostas dela.">
          <p>Peça para seguir no perfil da pessoa. Quando ela aceitar, a quest aparece para você.</p>
          <Link href={user ? "/" : loginPath(`/quest/${id}`)} className={`${button.button} ${button.primary}`}>
            {user ? "Voltar ao início" : "Entrar"}
          </Link>
        </Stage>
      );
    }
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
  const query = await searchParams;
  const nivel = query.nivel;
  const draft = typeof query.rascunho === "string" ? query.rascunho.slice(0, 1000) : undefined;
  const tab: Tab = nivel === "buracos" ? "wormholes" : (oneOf(DEPTH_LEVELS, nivel) ?? "surface");

  return (
    <>
      <JsonLd data={questGraph(deck)} />
      <QuestDetail key={`${deck.quest.id}:${user?.id}`} deck={deck} userId={user?.id ?? null} initialTab={tab} draft={draft} />
    </>
  );
}
