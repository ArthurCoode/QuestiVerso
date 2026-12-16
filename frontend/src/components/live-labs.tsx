import Link from "next/link";
import type { Lab } from "@/lib/types";
import { Avatar } from "./avatar";
import styles from "./live-labs.module.css";

export function LiveLabs({ labs }: { labs: Lab[] }) {
  if (labs.length === 0) {
    return null;
  }
  return (
    <nav className={styles.strip} aria-label="Laboratórios ao vivo agora">
      <ul>
        {labs.map((lab) => (
          <li key={lab.id}>
            <Link href={`/lab/${lab.id}`} className={styles.lab}>
              <span className={styles.ring}>
                <Avatar name={lab.host.displayName} src={lab.host.avatar} />
                <b>Ao vivo</b>
              </span>
              <span className={styles.name}>{lab.title ?? lab.quest.title}</span>
            </Link>
          </li>
        ))}
      </ul>
    </nav>
  );
}
