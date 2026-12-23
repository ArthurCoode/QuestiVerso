"use client";

import Link from "next/link";
import { loadLinks, useLinks } from "@/lib/links-store";
import { loginPath } from "@/lib/params";
import { jump, useTrail } from "@/lib/trail";
import type { QuestRef, QuestSummary } from "@/lib/types";
import { RELATION_NAMES } from "@/lib/vocabulary";
import button from "./button.module.css";
import { Icon } from "./icons";
import styles from "./quest-detail.module.css";
import wormhole from "./wormhole.module.css";

type Props = { quest: QuestSummary; userId: string | null; onOpen: () => void };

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

export function WormholePanel({ quest, userId, onOpen }: Props) {
  const state = useLinks(quest.id, true);
  const trail = useTrail();
  const here = trail.findIndex((step) => step.id === quest.id);
  const path = here > 0 || (here === 0 && trail.length > 1) ? trail : [];
  const doors = doorsOf(state);
  const from = { id: quest.id, title: quest.title };

  return (
    <section className={styles.panel} aria-label="Buracos de minhoca">
      <p className={styles.soft}>Buracos de minhoca ligam esta pergunta a outras: a que veio antes, a que aprofunda e a que discorda.</p>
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
          <button type="button" className={`${button.button} ${button.quiet}`} onClick={() => loadLinks(quest.id)}>
            Tentar de novo
          </button>
        </>
      ) : state?.status !== "ready" ? (
        <p className={styles.soft} aria-busy="true">
          Carregando buracos de minhoca...
        </p>
      ) : doors.length === 0 ? (
        <>
          <h2 className={styles.panelTitle}>Nenhum buraco de minhoca aberto ainda.</h2>
          <p className={styles.soft}>Ligue esta pergunta a outra e abra o primeiro caminho.</p>
        </>
      ) : (
        <>
          <h2 className={styles.panelTitle}>Para onde esta pergunta leva?</h2>
          <ul className={wormhole.doors} aria-label="Para onde ir">
            {doors.map((door) => (
              <li key={door.key}>
                <Link href={`/quest/${door.quest.id}`} className={wormhole.door} onClick={() => jump(from, door.quest)}>
                  <small>{door.label}</small>
                  <span>{door.quest.title}</span>
                  <Icon name="right" />
                </Link>
              </li>
            ))}
          </ul>
        </>
      )}

      <div className={styles.panelActions}>
        {userId ? (
          <button type="button" className={`${button.button} ${button.primary}`} onClick={onOpen}>
            <Icon name="wormhole" />
            Abrir buraco de minhoca
          </button>
        ) : (
          <Link href={loginPath(`/quest/${quest.id}`)} className={`${button.button} ${button.primary}`}>
            Entrar para abrir um caminho
          </Link>
        )}
        <Link href={userId ? `/nova?de=${quest.id}` : loginPath(`/nova?de=${quest.id}`)} className={`${button.button} ${button.quiet}`}>
          Fazer uma pergunta que nasce desta
        </Link>
      </div>
    </section>
  );
}
