"use client";

import { useEffect, useMemo, useState } from "react";
import { apiGet } from "./api-client";
import type { Author, Lab } from "./types";

const MAX_ORIGINS = 5;

export function useLabPeople(lab: Lab, live: Author[] = []): Record<string, Author> {
  const [earlier, setEarlier] = useState<Author[]>([]);

  useEffect(() => {
    if (!lab.forkedFrom) {
      return;
    }
    let active = true;
    (async () => {
      const found: Author[] = [];
      let next = lab.forkedFrom?.id;
      for (let step = 0; next && step < MAX_ORIGINS; step++) {
        const origin = await apiGet<Lab>(`/api/labs/${next}`).catch(() => null);
        if (!origin) {
          break;
        }
        found.push(origin.host, ...origin.people);
        next = origin.forkedFrom?.id;
      }
      if (active) {
        setEarlier(found);
      }
    })();
    return () => {
      active = false;
    };
  }, [lab.forkedFrom]);

  return useMemo(() => {
    const known: Record<string, Author> = {};
    [...earlier, lab.host, ...lab.people, ...live].forEach((person) => (known[person.id] = person));
    return known;
  }, [earlier, lab.host, lab.people, live]);
}
