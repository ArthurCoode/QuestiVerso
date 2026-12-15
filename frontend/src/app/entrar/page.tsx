import type { Metadata } from "next";
import { redirect } from "next/navigation";
import { LoginForm } from "@/components/login-form";
import { Stage } from "@/components/stage";
import { getCurrentUser } from "@/lib/api-server";
import { safeReturnPath } from "@/lib/params";

export const metadata: Metadata = { title: "Entrar", robots: { index: false } };

export default async function LoginPage({ searchParams }: PageProps<"/entrar">) {
  const returnTo = safeReturnPath((await searchParams).voltar);
  if (await getCurrentUser()) {
    redirect(returnTo);
  }
  return (
    <Stage art="paradox" title="Entrar" lead="Para criar quests, responder e dizer o que te fez pensar.">
      <LoginForm returnTo={returnTo} />
    </Stage>
  );
}
