"use client";

import Link from "next/link";
import { useState } from "react";
import { apiSend } from "@/lib/api-client";
import { ApiError } from "@/lib/api-error";
import type { Person } from "@/lib/types";
import { Avatar } from "./avatar";
import button from "./button.module.css";
import styles from "./profile.module.css";

type Props = { people: Person[]; privateProfile: boolean };

export function FollowRequests({ people: initial, privateProfile }: Props) {
  const [people, setPeople] = useState(initial);
  const [busy, setBusy] = useState<string | null>(null);
  const [status, setStatus] = useState("");

  async function answer(person: Person, accept: boolean) {
    setBusy(person.id);
    setStatus("");
    try {
      await apiSend(accept ? "POST" : "DELETE", `/api/me/follow-requests/${encodeURIComponent(person.username)}`);
      setPeople((current) => current.filter((item) => item.id !== person.id));
      setStatus(accept ? `${person.displayName} agora segue você.` : `Pedido de ${person.displayName} recusado. A pessoa não é avisada.`);
    } catch (error) {
      setStatus(error instanceof ApiError ? error.message : "Não foi possível responder agora.");
    } finally {
      setBusy(null);
    }
  }

  return (
    <>
      <p role="status" className={styles.handle}>
        {status}
      </p>
      {people.length === 0 ? (
        <div className={styles.empty}>
          <p>{privateProfile ? "Nenhum pedido esperando resposta." : "Seu perfil é aberto: qualquer pessoa pode seguir você sem pedir."}</p>
          {!privateProfile && <Link href="/configuracoes#privacidade">Tornar o perfil privado</Link>}
        </div>
      ) : (
        <ul className={styles.people}>
          {people.map((person) => (
            <li key={person.id} className={styles.person}>
              <Link href={`/u/${person.username}`} className={styles.personLink}>
                <Avatar name={person.displayName} src={person.avatar} />
                <span>
                  <strong>{person.displayName}</strong>
                  <small>@{person.username}</small>
                  {person.bio && <span className={styles.personBio}>{person.bio}</span>}
                </span>
              </Link>
              <div className={styles.answer}>
                <button
                  type="button"
                  className={`${button.button} ${button.primary} ${button.small}`}
                  onClick={() => answer(person, true)}
                  disabled={busy === person.id}
                  aria-label={`Aceitar ${person.displayName}`}
                >
                  Aceitar
                </button>
                <button
                  type="button"
                  className={`${button.button} ${button.quiet} ${button.small}`}
                  onClick={() => answer(person, false)}
                  disabled={busy === person.id}
                  aria-label={`Recusar ${person.displayName}`}
                >
                  Recusar
                </button>
              </div>
            </li>
          ))}
        </ul>
      )}
    </>
  );
}
