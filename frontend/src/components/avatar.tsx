import { initialOf, toneOf } from "@/lib/feed";
import styles from "./avatar.module.css";

export function Avatar({ name, size = "normal" }: { name: string; size?: "normal" | "large" }) {
  return (
    <span className={styles.avatar} data-tone={toneOf(name)} data-size={size} aria-hidden="true">
      {initialOf(name)}
    </span>
  );
}
