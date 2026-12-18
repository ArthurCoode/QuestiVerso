import type { Metadata } from "next";
import Link from "next/link";
import button from "@/components/button.module.css";
import { Stage } from "@/components/stage";

export const metadata: Metadata = { title: "Página não encontrada", robots: { index: false } };

export default function NotFound() {
  return (
    <Stage art="what_breaks" title="Não encontramos esta página" lead="O endereço pode estar errado, ou a quest pode ter saído do ar.">
      <Link href="/" className={`${button.button} ${button.primary}`}>
        Voltar ao feed
      </Link>
    </Stage>
  );
}
