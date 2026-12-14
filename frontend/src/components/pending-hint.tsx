"use client";

import { useLinkStatus } from "next/link";
import styles from "./pending-hint.module.css";

export function PendingHint() {
  const { pending } = useLinkStatus();
  return <span aria-hidden="true" className={styles.hint} data-pending={pending || undefined} />;
}
