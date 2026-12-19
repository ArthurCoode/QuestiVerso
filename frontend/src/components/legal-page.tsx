import Link from "next/link";
import type { ReactNode } from "react";
import { TERMS_DATE } from "@/lib/legal";
import { Icon } from "./icons";
import styles from "./legal-page.module.css";

type Props = { title: string; lead: string; summary: ReactNode[]; children: ReactNode; other: { href: string; label: string } };

export function LegalPage({ title, lead, summary, children, other }: Props) {
  return (
    <article className={styles.page}>
      <Link href="/" className={styles.back}>
        <Icon name="back" />
        Voltar ao QuestiVerso
      </Link>
      <header className={styles.head}>
        <h1>{title}</h1>
        <p>{lead}</p>
        <p>Versão de {TERMS_DATE}.</p>
      </header>
      <aside className={styles.summary} aria-labelledby="resumo">
        <h2 id="resumo">Em resumo</h2>
        <ul>
          {summary.map((item, index) => (
            <li key={index}>{item}</li>
          ))}
        </ul>
      </aside>
      <div className={styles.body}>{children}</div>
      <p className={styles.foot}>
        Leia também: <Link href={other.href}>{other.label}</Link>.
      </p>
    </article>
  );
}
