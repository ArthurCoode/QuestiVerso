import type { Metadata } from "next";
import { redirect } from "next/navigation";
import { RegisterForm } from "@/components/register-form";
import { Stage } from "@/components/stage";
import { getCurrentUser, getRegistrationRules } from "@/lib/api-server";
import { safeReturnPath } from "@/lib/params";

export const metadata: Metadata = { title: "Criar conta", robots: { index: false } };

export default async function RegisterPage({ searchParams }: PageProps<"/cadastro">) {
  const returnTo = safeReturnPath((await searchParams).voltar);
  if (await getCurrentUser()) {
    redirect(returnTo);
  }
  return (
    <Stage art="frontier" title="Criar conta" lead="Entre para o grupo de quem prefere uma boa pergunta a uma resposta pronta.">
      <RegisterForm returnTo={returnTo} rules={await getRegistrationRules()} />
    </Stage>
  );
}
