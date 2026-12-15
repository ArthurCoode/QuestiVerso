import type { ReactNode } from "react";
import type { QuestType } from "@/lib/types";
import { QuestArt } from "./quest-art";
import styles from "./stage.module.css";

type Props = { art: QuestType; title: string; lead?: ReactNode; children?: ReactNode; wide?: boolean };

export function Stage({ art, title, lead, children, wide = false }: Props) {
  return (
    <div className={styles.stage}>
      <QuestArt type={art} animate className={styles.art} />
      <section className={styles.card} data-wide={wide ? "" : undefined} aria-labelledby="palco-titulo">
        <div className={styles.heading}>
          <h1 id="palco-titulo">{title}</h1>
          {lead && <p>{lead}</p>}
        </div>
        {children}
      </section>
    </div>
  );
}
