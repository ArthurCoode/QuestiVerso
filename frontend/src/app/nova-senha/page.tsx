import type { Metadata } from "next";
import { NewPasswordForm } from "@/components/email-forms";
import { Stage } from "@/components/stage";

export const metadata: Metadata = { title: "Nova senha", robots: { index: false }, referrer: "no-referrer" };

export default async function NewPasswordPage({ searchParams }: PageProps<"/nova-senha">) {
  const code = (await searchParams).codigo;
  return (
    <Stage art="counterfactual" title="Nova senha" lead="Ao salvar, todas as sessões abertas da sua conta são encerradas.">
      <NewPasswordForm code={typeof code === "string" ? code : ""} />
    </Stage>
  );
}
