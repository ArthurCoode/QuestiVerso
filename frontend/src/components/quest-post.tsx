"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useLayoutEffect, useRef, useState, type ReactNode } from "react";
import { loadDeck, useDeck, type DeckState } from "@/lib/deck-store";
import { SLIDES, WORMHOLE_SLIDE, levelAt, snapIndex, totalAnswers } from "@/lib/feed";
import { hostOf } from "@/lib/format";
import { useTrail } from "@/lib/trail";
import { DEPTH_LEVELS, type Author, type Deck, type DepthLevel, type QuestSummary, type Reason, type ReportSubject } from "@/lib/types";
import { ANGLE_NAMES, LEVELS, TYPES } from "@/lib/vocabulary";
import { ActionMenu } from "./action-menu";
import { Avatar } from "./avatar";
import { EditedBadge } from "./edited-badge";
import { Icon } from "./icons";
import styles from "./quest-post.module.css";
import { QuestArt } from "./quest-art";
import rail from "./rail.module.css";
import { RichText } from "./rich-text";
import { ThinkButton } from "./think-button";
import { WormholeSlide } from "./wormhole-slide";

export type OpenAnswers = (level: DepthLevel, compose: boolean) => void;

type Props = {
  quest: QuestSummary;
  load: boolean;
  near: boolean;
  animate: boolean;
  initialDeck?: Deck;
  initialSlide?: number;
  reason?: Reason | null;
  headingLevel: 1 | 2;
  userId: string | null;
  onOpenAnswers: OpenAnswers;
  onShare: () => void;
  onDelete: () => void;
  onOpenWormholes: () => void;
  onOpenLabs: () => void;
  onReport: (subject: ReportSubject) => void;
  onError: (message: string) => void;
};

export function QuestPost(props: Props) {
  const { quest, load, near, animate, initialDeck, initialSlide = 0, reason, headingLevel, userId, onOpenAnswers, onShare, onDelete, onOpenWormholes, onOpenLabs, onReport, onError } = props;
  const router = useRouter();
  const trackRef = useRef<HTMLDivElement>(null);
  const [slide, setSlide] = useState(initialSlide);
  const state = useDeck(quest.id, load, initialDeck);
  const deck = state?.status === "ready" ? state.deck : undefined;
  const level = levelAt(slide);
  const top = level && deck ? deck.top[level] : null;
  const Title = headingLevel === 1 ? "h1" : "h2";
  const titleId = `quest-${quest.id}`;
  const returnTo = `/quest/${quest.id}${level ? `?nivel=${level}` : ""}`;
  const trail = useTrail();
  const here = trail.findIndex((step) => step.id === quest.id);
  const cameFrom = here > 0 ? trail[here - 1] : undefined;

  useLayoutEffect(() => {
    const track = trackRef.current;
    if (track && initialSlide > 0) {
      track.scrollLeft = initialSlide * track.clientWidth;
    }
  }, [initialSlide]);

  function goTo(target: number) {
    const track = trackRef.current;
    if (!track) {
      return;
    }
    const still = window.matchMedia("(prefers-reduced-motion: reduce)").matches;
    track.scrollTo({ left: target * track.clientWidth, behavior: still ? "auto" : "smooth" });
  }

  function onScroll() {
    const track = trackRef.current;
    if (track) {
      setSlide(snapIndex(track.scrollLeft, track.clientWidth, SLIDES));
    }
  }

  return (
    <article className={styles.post} data-slide={slide} data-quest={quest.id} aria-labelledby={titleId}>
      <div className={styles.card}>
        {near && <QuestArt type={quest.type} animate={animate} className={styles.art} />}
        <div className={styles.levels} role="group" aria-label="Níveis de profundidade">
          {DEPTH_LEVELS.map((option, index) => (
            <button
              key={option}
              type="button"
              data-reached={slide > index ? "" : undefined}
              aria-current={slide === index + 1 ? "step" : undefined}
              onClick={() => goTo(index + 1)}
            >
              {LEVELS[option].name}
            </button>
          ))}
          <button
            type="button"
            className={styles.wormholeStep}
            aria-label="Buracos de minhoca"
            data-reached={slide >= WORMHOLE_SLIDE ? "" : undefined}
            aria-current={slide === WORMHOLE_SLIDE ? "step" : undefined}
            onClick={() => goTo(WORMHOLE_SLIDE)}
          >
            <Icon name="wormhole" />
          </button>
        </div>
        <div
          ref={trackRef}
          className={styles.track}
          data-track=""
          tabIndex={0}
          role="group"
          aria-label="Capa e níveis. Use as setas para os lados para aprofundar."
          onScroll={onScroll}
        >
          <section className={`${styles.slide} ${styles.cover}`} aria-label="Capa" inert={slide !== 0}>
            {reason ? (
              <p className={styles.from}>
                <Icon name="person" />
                <span>
                  <Link href={`/u/${reason.actor.username}`}>{reason.actor.displayName}</Link>{" "}
                  {reason.kind === "created" ? "criou esta quest" : `respondeu ${reason.level ? LEVELS[reason.level].in : ""}`}
                </span>
              </p>
            ) : cameFrom && (
              <p className={styles.from}>
                <Icon name="wormhole" />
                <span>
                  Veio de <Link href={`/quest/${cameFrom.id}`}>{cameFrom.title}</Link>
                </span>
              </p>
            )}
            <div className={styles.who}>
              <AuthorLink author={quest.author}>
                <EditedBadge at={deck?.quest.editedAt ?? quest.editedAt} />
                <small>@{quest.author.username}</small>
              </AuthorLink>
              {userId === quest.author.id ? (
                <ActionMenu
                  label="Opções da quest"
                  className={styles.options}
                  actions={[
                    { label: "Editar", icon: "edit", onSelect: () => router.push(`/quest/${quest.id}/editar`) },
                    { label: "Apagar", icon: "trash", danger: true, onSelect: onDelete },
                  ]}
                />
              ) : (
                userId && (
                  <ActionMenu
                    label="Opções da quest"
                    className={styles.options}
                    actions={[
                      {
                        label: "Denunciar",
                        icon: "flag",
                        danger: true,
                        onSelect: () => onReport({ type: "quest", id: quest.id, label: quest.title }),
                      },
                    ]}
                  />
                )
              )}
            </div>
            <Title id={titleId} className={styles.title}>
              {quest.title}
            </Title>
            {deck?.quest.context && (
              <div className={styles.context}>
                <RichText text={deck.quest.context} />
              </div>
            )}
            <p className={styles.tags}>
              <b data-type={quest.type}>{TYPES[quest.type].name}</b> em {quest.areas.map((area) => area.name).join(" e ")}
            </p>
            <button type="button" className={styles.go} onClick={() => goTo(1)}>
              Começar pela Superfície
              <Icon name="right" />
            </button>
          </section>
          {DEPTH_LEVELS.map((option, index) => (
            <LevelSlide
              key={option}
              questId={quest.id}
              level={option}
              state={state}
              hidden={slide !== index + 1}
              onOpenAnswers={onOpenAnswers}
            />
          ))}
          <WormholeSlide
            quest={quest}
            load={load && slide >= WORMHOLE_SLIDE - 1}
            hidden={slide !== WORMHOLE_SLIDE}
            userId={userId}
            onOpen={onOpenWormholes}
          />
        </div>
      </div>
      <div className={rail.rail}>
        {top && (
          <ThinkButton key={top.id} contribution={top} userId={userId} returnTo={returnTo} variant="rail" onError={onError} />
        )}
        <button type="button" className={rail.action} onClick={() => onOpenAnswers(level ?? "surface", false)}>
          <span className="visually-hidden">Ver respostas</span>
          <span className={rail.bubble}>
            <Icon name="chat" />
          </span>
          <span className={rail.count}>{deck ? totalAnswers(deck.quest.contributionCounts) : ""}</span>
        </button>
        <button type="button" className={rail.action} onClick={onOpenLabs}>
          <span className="visually-hidden">Laboratórios</span>
          <span className={rail.bubble}>
            <Icon name="lab" />
          </span>
          <span className={rail.count} aria-hidden="true">
            Lab
          </span>
        </button>
        <button type="button" className={rail.action} onClick={onShare}>
          <span className={rail.bubble}>
            <Icon name="share" />
          </span>
          <span className={rail.count}>Enviar</span>
        </button>
      </div>
    </article>
  );
}

function AuthorLink({ author, children }: { author: Author; children: ReactNode }) {
  return (
    <Link href={`/u/${author.username}`} className={styles.author}>
      <Avatar name={author.displayName} />
      <span>
        {author.displayName}
        {children}
      </span>
    </Link>
  );
}

type SlideProps = {
  questId: string;
  level: DepthLevel;
  state: DeckState | undefined;
  hidden: boolean;
  onOpenAnswers: OpenAnswers;
};

function LevelSlide({ questId, level, state, hidden, onOpenAnswers }: SlideProps) {
  const { name, to } = LEVELS[level];

  if (state?.status !== "ready") {
    return (
      <section className={`${styles.slide} ${styles.answer}`} aria-label={name} inert={hidden}>
        <p className={styles.eyebrow}>{name}</p>
        {state?.status === "error" ? (
          <>
            <p className={styles.soft}>{state.message}</p>
            <button type="button" className={styles.ghost} onClick={() => loadDeck(questId)}>
              Tentar de novo
            </button>
          </>
        ) : (
          <div className={styles.skeleton} aria-busy="true">
            <span className="visually-hidden">Carregando respostas</span>
          </div>
        )}
      </section>
    );
  }

  const top = state.deck.top[level];
  const count = state.deck.quest.contributionCounts[level];

  if (!top) {
    return (
      <section className={`${styles.slide} ${styles.answer} ${styles.none}`} aria-label={name} inert={hidden}>
        <p className={styles.eyebrow}>{name}</p>
        <h3>Ninguém chegou {to} ainda.</h3>
        <p className={styles.soft}>A primeira resposta daqui pode ser sua.</p>
        <button type="button" className={styles.go} onClick={() => onOpenAnswers(level, true)}>
          Responder
        </button>
      </section>
    );
  }

  const source = top.sources[0];

  return (
    <section className={`${styles.slide} ${styles.answer}`} aria-label={name} inert={hidden}>
      <p className={styles.eyebrow}>{name}</p>
      <div className={styles.who}>
        <AuthorLink author={top.author}>
          <EditedBadge at={top.editedAt} />
          <small>{ANGLE_NAMES[top.angle]}</small>
        </AuthorLink>
      </div>
      <div className={styles.body}>
        <RichText text={top.body} />
      </div>
      {source && (
        <a className={styles.source} href={source.url} target="_blank" rel="noopener noreferrer nofollow ugc">
          <Icon name="link" />
          {hostOf(source.url)}
        </a>
      )}
      <button type="button" className={styles.more} onClick={() => onOpenAnswers(level, false)}>
        {count > 1 ? `Ver as ${count} respostas` : "Ler a resposta inteira"}
      </button>
    </section>
  );
}
