import type { Metadata } from "next";
import Link from "next/link";
import styles from "./form-page.module.css";
import button from "@/components/button.module.css";

export const metadata: Metadata = { title: "Página não encontrada" };

export default function NotFound() {
  return (
    <>
      <div className={styles.heading}>
        <h1>Não encontramos esta página</h1>
        <p>O endereço pode estar errado, ou a quest pode ter saído do ar.</p>
      </div>
      <Link href="/" className={`${button.button} ${button.primary}`}>
        Ver todas as quests
      </Link>
    </>
  );
}
