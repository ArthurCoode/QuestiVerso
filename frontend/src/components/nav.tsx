"use client";

import Link from "next/link";
import { usePathname, useSearchParams } from "next/navigation";
import { loginPath } from "@/lib/params";
import { Icon, type IconName } from "./icons";
import styles from "./nav.module.css";

type Item = { href: string; label: string; icon: IconName; current: boolean; create?: boolean };

export function Nav({ signedIn }: { signedIn: boolean }) {
  const pathname = usePathname();
  const search = useSearchParams().toString();
  const here = search ? `${pathname}?${search}` : pathname;
  const onAccountPage = pathname === "/entrar" || pathname === "/cadastro";

  const items: Item[] = [
    { href: "/", label: "Início", icon: "home", current: pathname === "/" || pathname === "/seguindo" },
    { href: "/explorar", label: "Explorar", icon: "explore", current: pathname === "/explorar" },
    { href: "/nova", label: "Criar quest", icon: "plus", current: pathname === "/nova", create: true },
    signedIn
      ? { href: "/conta", label: "Conta", icon: "person", current: pathname === "/conta" }
      : { href: onAccountPage ? pathname : loginPath(here), label: "Entrar", icon: "person", current: onAccountPage },
  ];

  return (
    <nav className={styles.nav} aria-label="Principal">
      <Link href="/" className={styles.brand} aria-label="QuestiVerso, início">
        questi<strong>verso</strong>
      </Link>
      {items.map((item) => (
        <Link
          key={item.label}
          href={item.href}
          className={item.create ? `${styles.item} ${styles.create}` : styles.item}
          aria-current={item.current ? "page" : undefined}
          prefetch={item.create ? false : undefined}
        >
          <Icon name={item.icon} />
          <span>{item.label}</span>
        </Link>
      ))}
    </nav>
  );
}
