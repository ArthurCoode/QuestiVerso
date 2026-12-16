import Link from "next/link";
import type { ReactNode } from "react";
import type { Lab } from "@/lib/types";
import { LAB_TYPES } from "@/lib/vocabulary";
import { Icon } from "./icons";
import styles from "./lab.module.css";

export function LabHeader({ lab, live, children }: { lab: Lab; live: boolean; children?: ReactNode }) {
  return (
    <header className={styles.top}>
      <Link href={`/quest/${lab.quest.id}`} className={styles.back} aria-label="Voltar para a quest">
        <Icon name="back" />
      </Link>
      <div className={styles.heading}>
        <p className={styles.kicker}>
          {live ? <span className={styles.live}>Ao vivo</span> : <span className={styles.replayBadge}>Replay</span>}
          Laboratório · {LAB_TYPES[lab.type].name}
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
