import Link from "next/link";
import type { Fact } from "@/lib/facts";
import { plural } from "@/lib/format";
import type { Area, Lab } from "@/lib/types";
import { LAB_TYPES } from "@/lib/vocabulary";
import { Avatar } from "./avatar";
import styles from "./feed-break.module.css";
import { Icon } from "./icons";

export function FactBreak({ fact, area }: { fact: Fact; area: Area | undefined }) {
  const ask = `/nova?pergunta=${encodeURIComponent(fact.question)}&area=${fact.area}`;
  return (
    <section className={styles.fact} aria-label="Você sabia?">
      <p className={styles.eyebrow}>
        <Icon name="think" />
        Você sabia?
      </p>
      <p className={styles.text}>{fact.text}</p>
      <p className={styles.source}>
        {area && <span className={styles.area}>{area.name}</span>}
        Fonte: {fact.source}
      </p>
      <div className={styles.question}>
        <p>
          Uma pergunta para puxar o fio: <b>{fact.question}</b>
        </p>
        <div className={styles.actions}>
          <Link href={ask} prefetch={false} className={styles.primary}>
            Criar quest sobre isso
          </Link>
          {area && (
            <Link href={`/explorar?area=${area.slug}`} className={styles.secondary}>
              Explorar {area.name}
            </Link>
          )}
        </div>
      </div>
    </section>
  );
}

export function LabBreak({ lab }: { lab: Lab }) {
  const people = lab.people.slice(0, 5);
  return (
    <section className={styles.lab} aria-label="Laboratório ao vivo">
      <p className={styles.live}>
        <span className={styles.pulse} aria-hidden="true" />
        Ao vivo agora · {LAB_TYPES[lab.type].name}
      </p>
      <h2 className={styles.title}>{lab.title ?? lab.quest.title}</h2>
      {lab.title && <p className={styles.quest}>Sobre: {lab.quest.title}</p>}
      <div className={styles.people}>
        <span className={styles.faces} aria-hidden="true">
          {people.map((person) => (
            <Avatar key={person.id} name={person.displayName} src={person.avatar} size="small" />
          ))}
        </span>
        <span>
          <b>{lab.host.displayName}</b>{" "}
          {lab.people.length > 1 ? `e mais ${plural(lab.people.length - 1, "pessoa", "pessoas")} pensando junto` : "está na sala esperando companhia"}
        </span>
      </div>
      <Link href={`/lab/${lab.id}`} className={styles.enter}>
        Entrar na sala
      </Link>
    </section>
  );
}
