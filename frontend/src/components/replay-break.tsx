"use client";

import Link from "next/link";
import { useEffect, useRef, useState } from "react";
import * as Y from "yjs";
import { BOARD_HEIGHT, BOARD_WIDTH, CARD_WIDTH, pathOf, snapshot, type BoardSnapshot } from "@/lib/lab-board";
import { loadEvents } from "@/lib/lab-events";
import { timeline } from "@/lib/lab-replay";
import { compress, wrapText } from "@/lib/replay-preview";
import type { Lab } from "@/lib/types";
import { LAB_TYPES } from "@/lib/vocabulary";
import { Avatar } from "./avatar";
import styles from "./feed-break.module.css";
import { Icon } from "./icons";

const EMPTY: BoardSnapshot = { cards: [], strokes: [] };
const LINE = 30;

type Phase = "waiting" | "playing" | "done" | "failed";

export function ReplayBreak({ lab }: { lab: Lab }) {
  const ref = useRef<HTMLElement>(null);
  const [board, setBoard] = useState<BoardSnapshot>(EMPTY);
  const [phase, setPhase] = useState<Phase>("waiting");
  const [run, setRun] = useState(0);

  useEffect(() => {
    const element = ref.current;
    if (!element) {
      return;
    }
    let frame = 0;
    let cancelled = false;
    const doc = new Y.Doc();
    const observer = new IntersectionObserver(
      ([entry]) => {
        if (!entry?.isIntersecting) {
          return;
        }
        observer.disconnect();
        loadEvents(lab.id).then(
          (records) => {
            if (cancelled) {
              return;
            }
            const still = window.matchMedia("(prefers-reduced-motion: reduce)").matches;
            if (still || records.length === 0) {
              Y.transact(doc, () => records.forEach((record) => Y.applyUpdate(doc, record.payload)));
              setBoard(snapshot(doc));
              setPhase("done");
              return;
            }
            const times = compress(timeline(records.map((record) => record.at)).times);
            let applied = 0;
            const begin = performance.now();
            setPhase("playing");
            const tick = (now: number) => {
              const elapsed = now - begin;
              const start = applied;
              while (applied < records.length && (times[applied] ?? 0) <= elapsed) {
                applied += 1;
              }
              if (applied > start) {
                Y.transact(doc, () => records.slice(start, applied).forEach((record) => Y.applyUpdate(doc, record.payload)));
                setBoard(snapshot(doc));
              }
              if (applied < records.length) {
                frame = requestAnimationFrame(tick);
              } else {
                setPhase("done");
              }
            };
            frame = requestAnimationFrame(tick);
          },
          () => !cancelled && setPhase("failed"),
        );
      },
      { threshold: 0.35 },
    );
    observer.observe(element);
    return () => {
      cancelled = true;
      observer.disconnect();
      cancelAnimationFrame(frame);
      doc.destroy();
    };
  }, [lab.id, run]);

  const people = lab.people.slice(0, 5);

  return (
    <section ref={ref} className={styles.replay} aria-label="Replay de laboratório">
      <p className={styles.replayKicker}>
        <Icon name="play" />
        Replay · {LAB_TYPES[lab.type].name}
      </p>
      <h2 className={styles.title}>{lab.title ?? lab.quest.title}</h2>
      {lab.title && <p className={styles.quest}>Sobre: {lab.quest.title}</p>}
      <div className={styles.board} data-phase={phase}>
        <svg viewBox={`0 0 ${BOARD_WIDTH} ${BOARD_HEIGHT}`} role="img" aria-label={`Quadro do laboratório com ${board.cards.length} cartões e ${board.strokes.length} traços`}>
          {board.strokes.map((stroke) => (
            <path key={stroke.id} d={pathOf(stroke.points)} stroke={stroke.color} strokeWidth={stroke.width} fill="none" strokeLinecap="round" strokeLinejoin="round" />
          ))}
          {board.cards.map((card) => {
            const lines = wrapText(card.text, 26, 5);
            const height = Math.max(1, lines.length) * LINE + 36;
            return (
              <g key={card.id} className={styles.card} transform={`translate(${card.x} ${card.y})`}>
                <rect width={CARD_WIDTH} height={height} rx="18" />
                <text x="20" y="44">
                  {lines.map((line, index) => (
                    <tspan key={index} x="20" dy={index === 0 ? 0 : LINE}>
                      {line}
                    </tspan>
                  ))}
                </text>
              </g>
            );
          })}
        </svg>
        {phase === "waiting" && <span className={styles.boardNote}>Carregando o quadro...</span>}
        {phase === "failed" && <span className={styles.boardNote}>Não foi possível carregar o quadro.</span>}
        {phase === "done" && board.cards.length + board.strokes.length > 0 && (
          <button type="button" className={styles.again} onClick={() => setRun((value) => value + 1)} aria-label="Ver o quadro sendo montado de novo">
            <Icon name="play" />
          </button>
        )}
      </div>
      <div className={styles.people}>
        <span className={styles.faces} aria-hidden="true">
          {people.map((person) => (
            <Avatar key={person.id} name={person.displayName} src={person.avatar} size="small" />
          ))}
        </span>
        <span>
          <b>{lab.host.displayName}</b> {lab.people.length > 1 ? `e mais ${lab.people.length - 1} pensaram juntos` : "pensou em voz alta"}
        </span>
      </div>
      <Link href={`/lab/${lab.id}`} className={styles.watch}>
        Assistir ao replay completo
      </Link>
    </section>
  );
}
