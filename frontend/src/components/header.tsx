import Link from "next/link";
import type { CurrentUser } from "@/lib/types";
import button from "./button.module.css";
import styles from "./header.module.css";
import { LoginLink } from "./login-link";
import { LogoutButton } from "./logout-button";

export function Header({ user }: { user: CurrentUser | null }) {
  return (
    <header className={styles.header}>
      <div className={styles.inner}>
        <Link href="/" className={styles.brand} aria-label="QuestiVerso, página inicial">
          questi<strong>verso</strong>
        </Link>
        <nav className={styles.nav} aria-label="Conta">
          {user ? (
            <>
              <span className={styles.name} title={user.displayName}>
                {user.displayName}
              </span>
              <LogoutButton />
            </>
          ) : (
            <LoginLink />
          )}
          <Link href="/nova" className={`${button.button} ${button.primary}`}>
            Criar quest
          </Link>
        </nav>
      </div>
    </header>
  );
}
