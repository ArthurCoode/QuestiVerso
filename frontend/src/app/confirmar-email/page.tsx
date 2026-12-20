import type { Metadata } from "next";
import { ConfirmEmail } from "@/components/email-forms";
import { Stage } from "@/components/stage";

export const metadata: Metadata = { title: "Confirmar e-mail", robots: { index: false }, referrer: "no-referrer" };

export default async function ConfirmEmailPage({ searchParams }: PageProps<"/confirmar-email">) {
  const code = (await searchParams).codigo;
  return (
    <Stage art="how_why" title="Confirmar e-mail" lead="Um clique para provar que este e-mail é seu e liberar suas publicações.">
      <ConfirmEmail code={typeof code === "string" ? code : ""} />
    </Stage>
  );
}
