import type { Metadata } from "next";
import Link from "next/link";
import { Avatar } from "@/components/avatar";
import button from "@/components/button.module.css";
import { Stage } from "@/components/stage";
import { getLiveLabs } from "@/lib/api-server";
import { plural } from "@/lib/format";
import { SHARE_IMAGE } from "@/lib/site";
import { LAB_TYPES } from "@/lib/vocabulary";
import styles from "./salas.module.css";

export const metadata: Metadata = {
  title: "Salas ao vivo",
  description: "Laboratórios acontecendo agora no QuestiVerso: entre para debater, construir e resolver grandes perguntas junto com outras pessoas.",
  alternates: { canonical: "/salas" },
  openGraph: { url: "/salas", title: "Salas ao vivo no QuestiVerso", images: [SHARE_IMAGE] },
};

export default async function RoomsPage() {
  const labs = await getLiveLabs();

  if (labs.length === 0) {
    return (
      <Stage art="what_if" title="Nenhuma sala ao vivo agora" lead="Abra uma quest e comece um laboratório pelo menu dela. Quem segue você vê a sala aqui.">
        <Link href="/explorar" className={`${button.button} ${button.primary}`}>
          Procurar uma quest
        </Link>
      </Stage>
    );
  }

  return (
    <div className={styles.page}>
      <header className={styles.head}>
        <h1>Salas</h1>
        <p>Laboratórios acontecendo agora. Entre para pensar junto ou só assistir.</p>
      </header>
      <ul className={styles.list}>
        {labs.map((lab) => (
          <li key={lab.id}>
            <Link href={`/lab/${lab.id}`} className={styles.room}>
              <p className={styles.meta}>
                <span className={styles.live}>Ao vivo</span>
                {LAB_TYPES[lab.type].name} · {plural(lab.people.length, "pessoa", "pessoas")}
              </p>
              <h2>{lab.title ?? lab.quest.title}</h2>
              {lab.title && <p className={styles.quest}>{lab.quest.title}</p>}
              <p className={styles.host}>
                <Avatar name={lab.host.displayName} src={lab.host.avatar} size="small" />
                <span>
                  Aberta por <b>{lab.host.displayName}</b>
                </span>
                <span className={styles.enter}>Entrar</span>
              </p>
            </Link>
          </li>
        ))}
      </ul>
    </div>
  );
}
