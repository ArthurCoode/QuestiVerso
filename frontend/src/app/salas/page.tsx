import type { Metadata } from "next";
import Link from "next/link";
import { Avatar } from "@/components/avatar";
import button from "@/components/button.module.css";
import { Stage } from "@/components/stage";
import { getLiveLabs, getUpcomingLabs } from "@/lib/api-server";
import { plural } from "@/lib/format";
import { formatWhen } from "@/lib/schedule";
import { SHARE_IMAGE } from "@/lib/site";
import type { Lab } from "@/lib/types";
import { LAB_TYPES } from "@/lib/vocabulary";
import styles from "./salas.module.css";

export const metadata: Metadata = {
  title: "Salas ao vivo",
  description: "Laboratórios acontecendo agora e agendados no QuestiVerso: entre para debater, construir e resolver grandes perguntas junto com outras pessoas.",
  alternates: { canonical: "/salas" },
  openGraph: { url: "/salas", title: "Salas ao vivo no QuestiVerso", images: [SHARE_IMAGE] },
};

export default async function RoomsPage() {
  const [labs, upcoming] = await Promise.all([getLiveLabs(), getUpcomingLabs()]);

  if (labs.length === 0 && upcoming.length === 0) {
    return (
      <Stage art="what_if" title="Nenhuma sala ao vivo agora" lead="Abra uma quest e comece ou agende um laboratório pelo menu dela. Quem segue você vê a sala aqui.">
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
        <p>Laboratórios acontecendo agora e os que estão marcados. Entre para pensar junto ou só assistir.</p>
      </header>
      {labs.length > 0 && (
        <section aria-labelledby="ao-vivo">
          <h2 id="ao-vivo" className={styles.section}>
            Ao vivo agora
          </h2>
          <ul className={styles.list}>
            {labs.map((lab) => (
              <Room key={lab.id} lab={lab} />
            ))}
          </ul>
        </section>
      )}
      {upcoming.length > 0 && (
        <section aria-labelledby="agendados">
          <h2 id="agendados" className={styles.section}>
            Agendados
          </h2>
          <ul className={styles.list}>
            {upcoming.map((lab) => (
              <Room key={lab.id} lab={lab} />
            ))}
          </ul>
        </section>
      )}
    </div>
  );
}

function Room({ lab }: { lab: Lab }) {
  const live = lab.status === "live";
  return (
    <li>
      <Link href={`/lab/${lab.id}`} className={styles.room}>
        <p className={styles.meta}>
          {live ? <span className={styles.live}>Ao vivo</span> : <span className={styles.soon}>{formatWhen(lab.scheduledFor ?? "")}</span>}
          {LAB_TYPES[lab.type].name} · {live ? plural(lab.people.length, "pessoa", "pessoas") : plural(lab.reminders, "pessoa avisada", "pessoas avisadas")}
        </p>
        <h3>{lab.title ?? lab.quest.title}</h3>
        {lab.title && <p className={styles.quest}>{lab.quest.title}</p>}
        <p className={styles.host}>
          <Avatar name={lab.host.displayName} src={lab.host.avatar} size="small" />
          <span>
            {live ? "Aberta" : "Agendada"} por <b>{lab.host.displayName}</b>
          </span>
          <span className={styles.enter}>{live ? "Entrar" : "Ver"}</span>
        </p>
      </Link>
    </li>
  );
}
