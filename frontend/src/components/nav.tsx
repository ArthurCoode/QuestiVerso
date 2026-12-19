"use client";

import Link from "next/link";
import { usePathname, useSearchParams } from "next/navigation";
import { loginPath } from "@/lib/params";
import { BrandMark } from "./brand-mark";
import { Icon, type IconName } from "./icons";
import styles from "./nav.module.css";

type Item = { href: string; label: string; icon: IconName; current: boolean; create?: boolean };

export function Nav({ username }: { username: string | null }) {
  const pathname = usePathname();
  const search = useSearchParams().toString();
  const here = search ? `${pathname}?${search}` : pathname;
  const onAccountPage = pathname === "/entrar" || pathname === "/cadastro";
  const profile = username ? `/u/${username}` : null;

  const items: Item[] = [
    { href: "/", label: "Início", icon: "home", current: pathname === "/" || pathname === "/seguindo" },
    { href: "/explorar", label: "Explorar", icon: "explore", current: pathname === "/explorar" },
    { href: "/nova", label: "Criar quest", icon: "ask", current: pathname === "/nova", create: true },
    { href: "/salas", label: "Salas", icon: "rooms", current: pathname === "/salas" || pathname.startsWith("/lab/") },
    profile
      ? { href: profile, label: "Perfil", icon: "person", current: pathname === profile || pathname.startsWith(`${profile}/`) || pathname === "/configuracoes" }
      : { href: onAccountPage ? pathname : loginPath(here), label: "Entrar", icon: "person", current: onAccountPage },
  ];

  return (
    <nav className={styles.nav} aria-label="Principal">
      <Link href="/" className={styles.brand} aria-label="QuestiVerso, início">
        <BrandMark className={styles.mark} />
        <span>
          questi<strong>verso</strong>
        </span>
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
      <p className={styles.legal}>
        <Link href="/termos">Termos</Link>
        <span aria-hidden="true"> · </span>
        <Link href="/privacidade">Privacidade</Link>
      </p>
    </nav>
  );
}
