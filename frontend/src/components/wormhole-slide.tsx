"use client";

import Link from "next/link";
import { loadLinks, useLinks } from "@/lib/links-store";
import { loginPath } from "@/lib/params";
import { jump, useTrail } from "@/lib/trail";
import type { QuestRef, QuestSummary } from "@/lib/types";
import { RELATION_NAMES } from "@/lib/vocabulary";
import { Icon } from "./icons";
import styles from "./quest-post.module.css";
import wormhole from "./wormhole.module.css";

const PREVIEW = 4;

type Props = {
  quest: QuestSummary;
  load: boolean;
  hidden: boolean;
  userId: string | null;
  onOpen: () => void;
};

export type Door = { quest: QuestRef; label: string; key: string };

export function doorsOf(state: ReturnType<typeof useLinks>): Door[] {
  if (state?.status !== "ready") {
    return [];
  }
  const seen = new Set<string>();
  const doors: Door[] = [];
  const add = (quest: QuestRef, label: string, key: string) => {
    if (!seen.has(quest.id)) {
      seen.add(quest.id);
      doors.push({ quest, label, key });
    }
  };
  state.links.outgoing.forEach((link) => add(link.quest, RELATION_NAMES[link.relation].name, `o${link.quest.id}`));
  state.links.incoming.forEach((link) => add(link.quest, RELATION_NAMES[link.relation].incoming, `i${link.quest.id}`));
  state.nearby.forEach((node) => add(node, "A dois saltos", `n${node.id}`));
  return doors;
}

export function WormholeSlide({ quest, load, hidden, userId, onOpen }: Props) {
  const state = useLinks(quest.id, load);
  const trail = useTrail();
  const here = trail.findIndex((step) => step.id === quest.id);
  const path = here > 0 || (here === 0 && trail.length > 1) ? trail : [];
  const doors = doorsOf(state);
  const from = { id: quest.id, title: quest.title };

  return (
    <section className={`${styles.slide} ${styles.answer} ${wormhole.slide}`} aria-label="Buracos de minhoca" inert={hidden}>
      <p className={styles.eyebrow}>Buracos de minhoca</p>

      {path.length > 0 && (
        <nav aria-label="Seu caminho" className={wormhole.trail}>
          <ol>
            {path.map((step) => (
              <li key={step.id} aria-current={step.id === quest.id ? "step" : undefined}>
                {step.id === quest.id ? (
                  <span>{step.title}</span>
                ) : (
                  <Link href={`/quest/${step.id}`} onClick={() => jump(from, step)}>
                    {step.title}
                  </Link>
                )}
              </li>
            ))}
          </ol>
        </nav>
      )}

      {state?.status === "error" ? (
        <>
          <p className={styles.soft}>{state.message}</p>
          <button type="button" className={styles.ghost} onClick={() => loadLinks(quest.id)}>
            Tentar de novo
          </button>
        </>
      ) : state?.status !== "ready" ? (
        <div className={styles.skeleton} aria-busy="true">
          <span className="visually-hidden">Carregando buracos de minhoca</span>
        </div>
      ) : doors.length === 0 ? (
        <>
          <h3 className={wormhole.heading}>Nenhum buraco de minhoca aberto ainda.</h3>
          <p className={styles.soft}>Ligue esta pergunta a outra e abra o primeiro caminho.</p>
        </>
      ) : (
        <>
          <h3 className={wormhole.heading}>Para onde esta pergunta leva?</h3>
          <ul className={wormhole.doors} aria-label="Para onde ir">
            {doors.slice(0, PREVIEW).map((door) => (
              <li key={door.key}>
                <Link href={`/quest/${door.quest.id}`} className={wormhole.door} onClick={() => jump(from, door.quest)}>
                  <small>{door.label}</small>
                  <span>{door.quest.title}</span>
                  <Icon name="right" />
                </Link>
              </li>
            ))}
          </ul>
          {doors.length > PREVIEW && (
            <button type="button" className={styles.more} onClick={onOpen}>
              Ver todos os {doors.length}
            </button>
          )}
        </>
      )}

      <div className={wormhole.actions}>
        {userId ? (
          <button type="button" className={styles.go} onClick={onOpen}>
            <Icon name="wormhole" />
            Abrir buraco de minhoca
          </button>
        ) : (
          <Link href={loginPath(`/quest/${quest.id}`)} className={styles.go}>
            Entrar para abrir um caminho
          </Link>
        )}
        <Link href={userId ? `/nova?de=${quest.id}` : loginPath(`/nova?de=${quest.id}`)} className={styles.more}>
          Fazer uma pergunta que nasce desta
        </Link>
      </div>
    </section>
  );
}
