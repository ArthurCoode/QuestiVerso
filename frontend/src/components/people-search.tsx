"use client";

import Link from "next/link";
import { useEffect, useState } from "react";
import { apiGet } from "@/lib/api-client";
import { ApiError } from "@/lib/api-error";
import type { Page, Person, QuestSummary } from "@/lib/types";
import { TYPES } from "@/lib/vocabulary";
import { PersonRow } from "./people-list";
import styles from "./explore-grid.module.css";
import profile from "./profile.module.css";

type Result = { term: string; quests?: QuestSummary[]; people?: Person[]; error?: string };

type Props = { term: string; userId: string | null };

const WAIT_MS = 250;

export function PeopleSearch({ term, userId }: Props) {
  const [result, setResult] = useState<Result>({ term: "" });
  const [followError, setFollowError] = useState("");

  useEffect(() => {
    let current = true;
    const onlyPeople = term.startsWith("@");
    const timer = window.setTimeout(async () => {
      try {
        const query = encodeURIComponent(term);
        const [quests, people] = await Promise.all([
          onlyPeople ? Promise.resolve({ items: [] as QuestSummary[] }) : apiGet<Page<QuestSummary>>(`/api/quests?q=${query}`),
          apiGet<Page<Person>>(`/api/users?q=${query}`),
        ]);
        if (current) {
          setResult({ term, quests: quests.items, people: people.items });
        }
      } catch (error) {
        if (current) {
          setResult({ term, error: error instanceof ApiError ? error.message : "Não foi possível buscar agora." });
        }
      }
    }, WAIT_MS);
    return () => {
      current = false;
      window.clearTimeout(timer);
    };
  }, [term]);

  const ready = result.term === term;
  const returnTo = `/explorar?busca=${encodeURIComponent(term)}`;
  const quests = result.quests ?? [];
  const people = result.people ?? [];

  if (!ready) {
    return (
      <div className={styles.results} aria-busy="true">
        <p className={styles.searching}>Buscando...</p>
      </div>
    );
  }

  if (result.error) {
    return (
      <div className={styles.results}>
        <p role="alert" className={styles.searching}>
          {result.error}
        </p>
      </div>
    );
  }

  if (quests.length === 0 && people.length === 0) {
    return (
      <div className={styles.results}>
        <p className={styles.searching}>Nada encontrado para “{term}”. Tente outra palavra.</p>
      </div>
    );
  }

  return (
    <div className={styles.results}>
      {quests.length > 0 && (
        <section aria-label="Quests encontradas">
          <h2 className={styles.resultsHeading}>Quests</h2>
          <ul className={styles.found}>
            {quests.map((quest) => (
              <li key={quest.id}>
                <Link href={`/quest/${quest.id}`} prefetch={false} className={styles.foundQuest}>
                  <small data-type={quest.type}>{TYPES[quest.type].name}</small>
                  <span>{quest.title}</span>
                </Link>
              </li>
            ))}
          </ul>
        </section>
      )}
      {people.length > 0 && (
        <section aria-label="Pessoas encontradas">
          <h2 className={styles.resultsHeading}>Pessoas</h2>
          <p role="status" className={profile.error}>
            {followError}
          </p>
          <ul className={profile.people}>
            {people.map((person) => (
              <PersonRow key={person.id} person={person} userId={userId} returnTo={returnTo} onError={setFollowError} />
            ))}
          </ul>
        </section>
      )}
    </div>
  );
}
