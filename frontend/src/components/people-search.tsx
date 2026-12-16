"use client";

import { useEffect, useState } from "react";
import { apiGet } from "@/lib/api-client";
import { ApiError } from "@/lib/api-error";
import type { Page, Person } from "@/lib/types";
import { PersonRow } from "./people-list";
import styles from "./explore-grid.module.css";
import profile from "./profile.module.css";

type Result = { term: string; people?: Person[]; error?: string };

type Props = { term: string; userId: string | null };

const WAIT_MS = 250;

export function PeopleSearch({ term, userId }: Props) {
  const [result, setResult] = useState<Result>({ term: "" });
  const [followError, setFollowError] = useState("");

  useEffect(() => {
    let current = true;
    const timer = window.setTimeout(async () => {
      try {
        const page = await apiGet<Page<Person>>(`/api/users?q=${encodeURIComponent(term)}`);
        if (current) {
          setResult({ term, people: page.items });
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

  return (
    <section className={styles.results} aria-label="Pessoas encontradas" aria-busy={!ready}>
      {!ready ? (
        <p className={styles.searching}>Buscando...</p>
      ) : result.error ? (
        <p role="alert" className={styles.searching}>
          {result.error}
        </p>
      ) : result.people && result.people.length > 0 ? (
        <>
          <p role="status" className={profile.error}>
            {followError}
          </p>
          <ul className={profile.people}>
            {result.people.map((person) => (
              <PersonRow key={person.id} person={person} userId={userId} returnTo={returnTo} onError={setFollowError} />
            ))}
          </ul>
        </>
      ) : (
        <p className={styles.searching}>Ninguém encontrado para “{term}”.</p>
      )}
    </section>
  );
}
