"use client";

import Link from "next/link";
import { useRouter } from "next/navigation";
import { useTransition } from "react";
import { QUEST_TYPES, type Area, type QuestType } from "@/lib/types";
import { TYPES } from "@/lib/vocabulary";
import { PendingHint } from "./pending-hint";
import styles from "./quest-filters.module.css";

type Props = { areas: Area[]; area?: string; type?: QuestType };

function homePath(area?: string, type?: string): string {
  const params = new URLSearchParams();
  if (area) params.set("area", area);
  if (type) params.set("tipo", type);
  return params.size > 0 ? `/?${params}` : "/";
}

export function QuestFilters({ areas, area, type }: Props) {
  const router = useRouter();
  const [pending, startTransition] = useTransition();

  return (
    <div className={styles.filters}>
      <nav aria-label="Áreas">
        <ul className={styles.areas}>
          {[{ slug: undefined, name: "Todas as áreas" }, ...areas].map((option) => (
            <li key={option.slug ?? "all"}>
              <Link
                href={homePath(option.slug, type)}
                scroll={false}
                prefetch={false}
                aria-current={option.slug === area ? "true" : undefined}
              >
                {option.name}
                <PendingHint />
              </Link>
            </li>
          ))}
        </ul>
      </nav>
      <label className={styles.type}>
        Tipo
        <select
          value={type ?? ""}
          disabled={pending}
          onChange={(event) => {
            const path = homePath(area, event.target.value);
            startTransition(() => router.push(path, { scroll: false }));
          }}
        >
          <option value="">Todos</option>
          {QUEST_TYPES.map((value) => (
            <option key={value} value={value}>
              {TYPES[value].name}
            </option>
          ))}
        </select>
      </label>
    </div>
  );
}
