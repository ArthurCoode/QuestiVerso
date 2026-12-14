import type { Metadata } from "next";
import Link from "next/link";
import { notFound } from "next/navigation";
import button from "@/components/button.module.css";
import { ContributionComposer } from "@/components/contribution-composer";
import { ContributionList } from "@/components/contribution-list";
import { DepthRail } from "@/components/depth-rail";
import { RichText } from "@/components/rich-text";
import { getContributions, getCurrentUser, getQuest } from "@/lib/api-server";
import { formatDate } from "@/lib/format";
import { loginPath, oneOf } from "@/lib/params";
import { DEPTH_LEVELS } from "@/lib/types";
import { LEVELS, TYPES } from "@/lib/vocabulary";
import styles from "./quest.module.css";

export async function generateMetadata({ params }: PageProps<"/quest/[id]">): Promise<Metadata> {
  const quest = await getQuest((await params).id);
  if (!quest) {
    return { title: "Quest não encontrada" };
  }
  const description = (quest.context ?? "Veja as respostas em quatro níveis de profundidade.").slice(0, 160);
  return { title: quest.title, description, openGraph: { title: quest.title, description, type: "article" } };
}

export default async function QuestPage({ params, searchParams }: PageProps<"/quest/[id]">) {
  const quest = await getQuest((await params).id);
  if (!quest) {
    notFound();
  }
  const level = oneOf(DEPTH_LEVELS, (await searchParams).nivel) ?? "surface";
  const [contributions, user] = await Promise.all([getContributions(quest.id, level), getCurrentUser()]);
  const { name, description } = LEVELS[level];

  return (
    <>
      <article className={styles.quest}>
        <p className={styles.type} data-type={quest.type}>
          {TYPES[quest.type].name}
        </p>
        <h1>{quest.title}</h1>
        {quest.context && (
          <div className={styles.context}>
            <RichText text={quest.context} />
          </div>
        )}
        <p className={styles.meta}>
          <span>{quest.areas.map((area) => area.name).join(", ")}</span>
          <span>
            {quest.author.displayName}, <time dateTime={quest.createdAt}>{formatDate(quest.createdAt)}</time>
          </span>
        </p>
      </article>

      <div className={styles.depth}>
        <DepthRail questId={quest.id} level={level} counts={quest.contributionCounts} />
        <section className={styles.level} aria-labelledby="nivel">
          <header>
            <h2 id="nivel">{name}</h2>
            <p>{description}</p>
          </header>
          {contributions.items.length > 0 ? (
            <ContributionList
              key={`${level}:${user?.id}:${contributions.items.map((item) => item.id).join()}`}
              questId={quest.id}
              level={level}
              firstPage={contributions}
              userId={user?.id ?? null}
            />
          ) : (
            <p className={styles.empty}>Ninguém respondeu neste nível ainda. A primeira resposta pode ser sua.</p>
          )}
          <div className={styles.respond}>
            {user ? (
              <ContributionComposer questId={quest.id} level={level} />
            ) : (
              <Link href={loginPath(`/quest/${quest.id}?nivel=${level}`)} className={`${button.button} ${button.primary}`}>
                Entrar para responder
              </Link>
            )}
          </div>
        </section>
      </div>
    </>
  );
}
