"use client";

import Link from "next/link";
import { useEffect, useRef, useState } from "react";
import * as Y from "yjs";
import { EMPTY_CHAT, chatSnapshot, type ChatSnapshot } from "@/lib/lab-chat";
import { loadEvents } from "@/lib/lab-events";
import { timeline } from "@/lib/lab-replay";
import { compress } from "@/lib/replay-preview";
import type { Lab } from "@/lib/types";
import { LAB_TYPES } from "@/lib/vocabulary";
import { Avatar } from "./avatar";
import styles from "./feed-break.module.css";
import { Icon } from "./icons";

const SHOWN = 4;
const LETTERS = 140;

type Phase = "waiting" | "playing" | "done" | "failed";

function short(text: string): string {
  const plain = text.replace(/\$+/g, "").replace(/\s+/g, " ").trim();
  return plain.length > LETTERS ? `${plain.slice(0, LETTERS - 1)}…` : plain;
}

export function ReplayBreak({ lab }: { lab: Lab }) {
  const ref = useRef<HTMLElement>(null);
  const [chat, setChat] = useState<ChatSnapshot>(EMPTY_CHAT);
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
              setChat(chatSnapshot(doc));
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
                setChat(chatSnapshot(doc));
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
  const names = Object.fromEntries([lab.host, ...lab.people].map((person) => [person.id, person]));
  const shown = chat.messages.slice(-SHOWN);

  return (
    <section ref={ref} className={styles.replay} aria-label="Replay de laboratório">
      <p className={styles.replayKicker}>
        <Icon name="play" />
        Replay · {LAB_TYPES[lab.type].name}
      </p>
      <h2 className={styles.title}>{lab.title ?? lab.quest.title}</h2>
      {lab.title && <p className={styles.quest}>Sobre: {lab.quest.title}</p>}
      <div className={styles.board} data-phase={phase} aria-label={`Conversa do laboratório com ${chat.messages.length} mensagens`} role="group">
        {shown.map((message) => {
          const author = names[message.by];
          const name = author?.displayName ?? "Alguém";
          return (
            <div key={message.id} className={styles.line}>
              <Avatar name={name} src={author?.avatar} size="small" />
              <p>
                <b>{name}</b>
                {short(message.text)}
              </p>
            </div>
          );
        })}
        {phase === "waiting" && <span className={styles.boardNote}>Carregando a conversa...</span>}
        {phase === "failed" && <span className={styles.boardNote}>Não foi possível carregar a conversa.</span>}
        {phase === "done" && chat.messages.length === 0 && <span className={styles.boardNote}>Este laboratório foi feito no formato antigo.</span>}
        {phase === "done" && chat.messages.length > 0 && (
          <button type="button" className={styles.again} onClick={() => setRun((value) => value + 1)} aria-label="Ver a conversa acontecendo de novo">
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
