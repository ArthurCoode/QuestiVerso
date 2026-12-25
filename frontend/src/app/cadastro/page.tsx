import type { Metadata } from "next";
import Link from "next/link";
import { redirect } from "next/navigation";
import { RegisterForm } from "@/components/register-form";
import { Stage } from "@/components/stage";
import { getCurrentUser, getRegistrationRules } from "@/lib/api-server";
import { loginPath, safeReturnPath } from "@/lib/params";

export const metadata: Metadata = { title: "Criar conta", robots: { index: false } };

export default async function RegisterPage({ searchParams }: PageProps<"/cadastro">) {
  const returnTo = safeReturnPath((await searchParams).voltar);
  if (await getCurrentUser()) {
    redirect(returnTo);
  }
  const rules = await getRegistrationRules();
  if (!rules.registrationOpen) {
    return (
      <Stage art="frontier" title="Cadastro fechado" lead="O cadastro de contas novas está pausado no momento. Tente de novo mais tarde.">
        <p>
          Já tem conta? <Link href={loginPath(returnTo)}>Entre</Link>.
        </p>
      </Stage>
    );
  }
  return (
    <Stage art="frontier" title="Criar conta" lead="Entre para o grupo de quem prefere uma boa pergunta a uma resposta pronta.">
      <RegisterForm returnTo={returnTo} rules={rules} />
    </Stage>
  );
}
