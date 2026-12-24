import Link from "next/link";
import type { ReactNode } from "react";
import type { Lab } from "@/lib/types";
import { LAB_TYPES } from "@/lib/vocabulary";
import { Icon } from "./icons";
import styles from "./lab.module.css";

const BADGES = { replay: "Replay", scheduled: "Agendado", canceled: "Cancelado" } as const;

export function LabHeader({ lab, state, children }: { lab: Lab; state: "live" | keyof typeof BADGES; children?: ReactNode }) {
  return (
    <header className={styles.top}>
      <Link href={`/quest/${lab.quest.id}`} className={styles.back} aria-label="Voltar para a quest">
        <Icon name="back" />
      </Link>
      <div className={styles.heading}>
        <p className={styles.kicker}>
          {state === "live" ? <span className={styles.live}>Ao vivo</span> : <span className={styles.replayBadge} data-state={state}>{BADGES[state]}</span>}
          <span className={styles.kind}>Laboratório · {LAB_TYPES[lab.type].name}</span>
        </p>
        <h1>{lab.title ?? lab.quest.title}</h1>
        {lab.title && (
          <Link href={`/quest/${lab.quest.id}`} className={styles.questLink}>
            {lab.quest.title}
          </Link>
        )}
      </div>
      <div className={styles.side}>{children}</div>
    </header>
  );
}
