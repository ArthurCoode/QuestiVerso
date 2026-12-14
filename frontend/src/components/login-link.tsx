"use client";

import Link from "next/link";
import { usePathname, useSearchParams } from "next/navigation";
import { loginPath } from "@/lib/params";
import button from "./button.module.css";

export function LoginLink() {
  const pathname = usePathname();
  const search = useSearchParams().toString();
  const isAccountPage = pathname === "/entrar" || pathname === "/cadastro";
  const href = isAccountPage ? "/entrar" : loginPath(search ? `${pathname}?${search}` : pathname);

  return (
    <Link href={href} className={`${button.button} ${button.plain}`}>
      Entrar
    </Link>
  );
}
