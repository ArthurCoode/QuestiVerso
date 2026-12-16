import Link from "next/link";
import type { Page, QuestSummary } from "@/lib/types";
import button from "./button.module.css";
import styles from "./profile.module.css";
import { Timeline } from "./timeline";

type Props = { username: string; firstPage: Page<QuestSummary>; isMe: boolean; userId: string | null };

export function ProfileQuests({ username, firstPage, isMe, userId }: Props) {
  return (
    <Timeline
      source={{ kind: "author", username }}
      firstPage={{ items: firstPage.items.map((quest) => ({ quest })), nextCursor: firstPage.nextCursor }}
      userId={userId}
      empty={
        <div className={styles.empty}>
          <p>{isMe ? "Você ainda não criou nenhuma quest." : "Nenhuma quest por aqui ainda."}</p>
          {isMe && (
            <Link href="/nova" className={`${button.button} ${button.primary}`}>
              Criar quest
            </Link>
          )}
        </div>
      }
    />
  );
}
