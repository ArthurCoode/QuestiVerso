"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useOptimistic, useTransition, type CSSProperties } from "react";
import { plural } from "@/lib/format";
import { DEPTH_LEVELS, type DepthLevel } from "@/lib/types";
import { LEVELS } from "@/lib/vocabulary";
import styles from "./depth-rail.module.css";

type Props = { questId: string; level: DepthLevel; counts: Record<DepthLevel, number> };

export function DepthRail({ questId, level, counts }: Props) {
  const router = useRouter();
  const [pending, startTransition] = useTransition();
  const [active, setActive] = useOptimistic(level);

  return (
    <nav className={styles.rail} aria-label="Níveis de profundidade" aria-busy={pending} data-level={active}>
      <ol style={{ "--position": DEPTH_LEVELS.indexOf(active) } as CSSProperties}>
        {DEPTH_LEVELS.map((option) => {
          const href = `/quest/${questId}?nivel=${option}`;
          return (
            <li key={option}>
              <Link
                href={href}
                scroll={false}
                prefetch={false}
                aria-current={option === active ? "true" : undefined}
                onNavigate={(event) => {
                  event.preventDefault();
                  startTransition(() => {
                    setActive(option);
                    router.push(href, { scroll: false });
                  });
                }}
              >
                <span className={styles.name}>{LEVELS[option].name}</span>
                <span className={styles.count}>{plural(counts[option], "resposta", "respostas")}</span>
              </Link>
            </li>
          );
        })}
      </ol>
    </nav>
  );
}
