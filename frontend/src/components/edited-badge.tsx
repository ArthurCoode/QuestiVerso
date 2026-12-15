import { formatDate } from "@/lib/format";
import styles from "./edited-badge.module.css";

export function EditedBadge({ at }: { at: string | null }) {
  if (!at) {
    return null;
  }
  return (
    <span className={styles.badge} title={`Editado em ${formatDate(at)}`}>
      editado
    </span>
  );
}
