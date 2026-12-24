"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useEffect, useState } from "react";
import { apiSend } from "@/lib/api-client";
import { ApiError } from "@/lib/api-error";
import { forgetDeck, loadDeck, useDeck } from "@/lib/deck-store";
import { timeAgo } from "@/lib/format";
import { loginPath } from "@/lib/params";
import { shareLink } from "@/lib/share";
import { useTrail } from "@/lib/trail";
import { DEPTH_LEVELS, withoutReviewedMedia, type Contribution, type Deck, type DepthLevel, type ReportSubject } from "@/lib/types";
import { LEVELS } from "@/lib/vocabulary";
import { ActionMenu, type Action } from "./action-menu";
import { Avatar } from "./avatar";
import button from "./button.module.css";
import { ConfirmDialog } from "./confirm-dialog";
import { ContributionComposer } from "./contribution-composer";
import { ContributionList } from "./contribution-list";
import { EditedBadge } from "./edited-badge";
import { Icon } from "./icons";
import { LabSheet } from "./lab-sheet";
import { QuestMedia, QuestTags } from "./quest-card";
import styles from "./quest-detail.module.css";
import { ReportDialog } from "./report-dialog";
import { RichText } from "./rich-text";
import { WormholePanel } from "./wormhole-panel";
import { WormholeSheet } from "./wormhole-sheet";
import { MediaReviewNote, QuestVideo } from "./quest-video";

export type Tab = DepthLevel | "wormholes";

type Writing = { compose: boolean; editing?: Contribution };

type Props = { deck: Deck; userId: string | null; initialTab: Tab; draft?: string };

const TAB_PARAM: Record<Tab, string> = { surface: "surface", orbit: "orbit", deep_dive: "deep_dive", abyss: "abyss", wormholes: "buracos" };

export function QuestDetail({ deck: initialDeck, userId, initialTab, draft }: Props) {
  const router = useRouter();
  const state = useDeck(initialDeck.quest.id, true, initialDeck);
  const deck = state?.status === "ready" ? state.deck : initialDeck;
  const quest = withoutReviewedMedia(deck.quest);
  const [tab, setTab] = useState<Tab>(initialTab);
  const [writing, setWriting] = useState<Writing>({ compose: Boolean(draft && userId && initialTab !== "wormholes") });
  const [startText, setStartText] = useState(draft);
  const [version, setVersion] = useState(0);
  const [status, setStatus] = useState("");
  const [deletingQuest, setDeletingQuest] = useState(false);
  const [deletingAnswer, setDeletingAnswer] = useState<Contribution | null>(null);
  const [reporting, setReporting] = useState<ReportSubject | null>(null);
  const [wormholes, setWormholes] = useState(false);
  const [labs, setLabs] = useState(false);
  const trail = useTrail();
  const here = trail.findIndex((step) => step.id === quest.id);
  const cameFrom = here > 0 ? trail[here - 1] : undefined;
  const isAuthor = userId === quest.author.id;
  const level = tab === "wormholes" ? null : tab;

  useEffect(() => {
    const url = new URL(window.location.href);
    url.searchParams.delete("rascunho");
    if (tab === "surface") {
      url.searchParams.delete("nivel");
    } else {
      url.searchParams.set("nivel", TAB_PARAM[tab]);
    }
    window.history.replaceState(window.history.state, "", url);
  }, [tab]);

  const actions: Action[] = isAuthor
    ? [
        { label: "Editar", icon: "edit", onSelect: () => router.push(`/quest/${quest.id}/editar`) },
        { label: "Apagar", icon: "trash", danger: true, onSelect: () => setDeletingQuest(true) },
      ]
    : userId
      ? [{ label: "Denunciar", icon: "flag", danger: true, onSelect: () => setReporting({ type: "quest", id: quest.id, label: quest.title }) }]
      : [];

  function choose(next: Tab) {
    setTab(next);
    setWriting({ compose: false });
    setStatus("");
  }

  function back() {
    if (window.history.length > 1) {
      router.back();
    } else {
      router.push("/");
    }
  }

  function startWriting(next: Parameters<typeof setWriting>[0]) {
    setStatus("");
    setWriting(next);
  }

  function saved(target: DepthLevel, text: string) {
    setWriting({ compose: false });
    setTab(target);
    setStatus(text);
    setVersion((count) => count + 1);
    loadDeck(quest.id, true);
  }

  async function share() {
    const result = await shareLink(quest.title, `/quest/${quest.id}`);
    setStatus(result === "copied" ? "Link copiado" : result === "failed" ? "Não conseguimos copiar o link" : "");
  }

  async function deleteQuest(): Promise<string | null> {
    try {
      await apiSend("DELETE", `/api/quests/${quest.id}`);
    } catch (error) {
      return error instanceof ApiError ? error.message : "Não foi possível apagar a quest.";
    }
    forgetDeck(quest.id);
    router.replace("/?aviso=quest-apagada");
    return null;
  }

  async function deleteAnswer(target: Contribution): Promise<string | null> {
    try {
      await apiSend("DELETE", `/api/contributions/${target.id}`);
    } catch (error) {
      return error instanceof ApiError ? error.message : "Não foi possível apagar a resposta.";
    }
    setDeletingAnswer(null);
    saved(target.depthLevel, "Resposta apagada.");
    return null;
  }

  const title = (
    <h1 className={styles.title} data-over={quest.image ? "" : undefined}>
      {quest.title}
    </h1>
  );

  return (
    <article className={styles.page} aria-label={quest.title} data-quest={quest.id}>
      <header className={styles.bar}>
        <button type="button" className={styles.icon} onClick={back} aria-label="Voltar">
          <Icon name="back" />
        </button>
        <span>Quest</span>
        <button type="button" className={styles.icon} onClick={share} aria-label="Enviar">
          <Icon name="share" />
        </button>
      </header>

      <div className={styles.content}>
        {cameFrom && (
          <p className={styles.from}>
            <Icon name="wormhole" />
            <span>
              Veio de <Link href={`/quest/${cameFrom.id}`}>{cameFrom.title}</Link>
            </span>
          </p>
        )}

        <div className={styles.head}>
          <Link href={`/u/${quest.author.username}`} className={styles.author}>
            <Avatar name={quest.author.displayName} src={quest.author.avatar} />
            <span>
              <b>{quest.author.displayName}</b>
              <small>
                @{quest.author.username} ·{" "}
                <time dateTime={quest.createdAt} suppressHydrationWarning>
                  {timeAgo(quest.createdAt)}
                </time>
              </small>
            </span>
          </Link>
          <EditedBadge at={quest.editedAt} />
          {actions.length > 0 && <ActionMenu label="Opções da quest" actions={actions} className={styles.menu} />}
        </div>

        {quest.image ? <QuestMedia quest={quest} title={title} eager sizes="(min-width: 56rem) 40rem, 100vw" /> : title}
        {quest.video && <QuestVideo video={quest.video} title={quest.title} />}
        {quest.imageReviewing && <MediaReviewNote text="Imagem em análise pela moderação" />}

        {quest.context && (
          <div className={styles.context}>
            <RichText text={quest.context} />
          </div>
        )}
        {!quest.image && <QuestTags quest={quest} />}

        <div className={styles.tools}>
          <button type="button" className={`${button.button} ${button.quiet} ${button.small}`} onClick={() => setLabs(true)}>
            <Icon name="lab" />
            Laboratórios
          </button>
        </div>

        <nav className={styles.tabs} aria-label="Níveis de profundidade">
          {DEPTH_LEVELS.map((option) => (
            <button key={option} type="button" aria-pressed={tab === option} onClick={() => choose(option)} title={LEVELS[option].description}>
              {LEVELS[option].name}
              <span>{quest.contributionCounts[option]}</span>
            </button>
          ))}
          <button type="button" aria-pressed={tab === "wormholes"} onClick={() => choose("wormholes")} title="Perguntas ligadas a esta">
            <Icon name="wormhole" />
            Buracos de minhoca
          </button>
        </nav>

        <p role="status" className={styles.status}>
          {status}
        </p>

        {level ? (
          <section className={styles.panel} aria-label={LEVELS[level].name}>
            {(writing.compose || writing.editing) && userId ? (
              <ContributionComposer
                key={writing.editing?.id ?? level}
                questId={quest.id}
                level={level}
                editing={writing.editing}
                initialBody={writing.editing ? undefined : startText}
                onCancel={() => {
                  setStartText(undefined);
                  setWriting({ compose: false });
                }}
                onSaved={(target) => {
                  setStartText(undefined);
                  saved(target, writing.editing ? "Resposta atualizada." : "Resposta publicada.");
                }}
              />
            ) : (
              <>
                <div className={styles.levelHead}>
                  <p className={styles.soft}>{LEVELS[level].description}</p>
                  {userId ? (
                    <button type="button" className={`${button.button} ${button.primary} ${button.small}`} onClick={() => startWriting({ compose: true })}>
                      Responder {LEVELS[level].in}
                    </button>
                  ) : (
                    <Link href={loginPath(`/quest/${quest.id}?nivel=${level}`)} className={`${button.button} ${button.primary} ${button.small}`}>
                      Entrar para responder
                    </Link>
                  )}
                </div>
                <ContributionList
                  key={`${level}:${version}`}
                  questId={quest.id}
                  level={level}
                  userId={userId}
                  onEdit={(contribution) => startWriting({ compose: false, editing: contribution })}
                  onDelete={setDeletingAnswer}
                  onReport={(contribution) =>
                    setReporting({ type: "contribution", id: contribution.id, label: `Resposta de ${contribution.author.displayName}` })
                  }
                />
              </>
            )}
          </section>
        ) : (
          <WormholePanel quest={quest} userId={userId} onOpen={() => setWormholes(true)} />
        )}
      </div>

      <WormholeSheet quest={wormholes ? quest : null} userId={userId} onClose={() => setWormholes(false)} />
      <LabSheet quest={labs ? quest : null} userId={userId} onClose={() => setLabs(false)} />
      <ReportDialog subject={reporting} onClose={() => setReporting(null)} />
      <ConfirmDialog
        open={deletingQuest}
        title="Apagar esta quest?"
        text="Ela sai do feed junto com as respostas. Você não poderá desfazer."
        confirmLabel="Apagar quest"
        onConfirm={deleteQuest}
        onClose={() => setDeletingQuest(false)}
      />
      <ConfirmDialog
        open={deletingAnswer !== null}
        title="Apagar esta resposta?"
        text="Ela sai da quest e perde as reações. Você não poderá desfazer."
        confirmLabel="Apagar resposta"
        onConfirm={() => (deletingAnswer ? deleteAnswer(deletingAnswer) : Promise.resolve(null))}
        onClose={() => setDeletingAnswer(null)}
      />
    </article>
  );
}
