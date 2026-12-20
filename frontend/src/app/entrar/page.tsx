import type { Metadata } from "next";
import { redirect } from "next/navigation";
import { LoginForm } from "@/components/login-form";
import { Stage } from "@/components/stage";
import { getCurrentUser } from "@/lib/api-server";
import { safeReturnPath } from "@/lib/params";

export const metadata: Metadata = { title: "Entrar", robots: { index: false } };

const NOTICES: Record<string, string> = {
  "senha-trocada": "Senha nova salva. Entre com ela para continuar.",
};

export default async function LoginPage({ searchParams }: PageProps<"/entrar">) {
  const params = await searchParams;
  const returnTo = safeReturnPath(params.voltar);
  const notice = typeof params.aviso === "string" ? NOTICES[params.aviso] : undefined;
  if (await getCurrentUser()) {
    redirect(returnTo);
  }
  return (
    <Stage art="paradox" title="Entrar" lead="Para criar quests, responder e dizer o que te fez pensar.">
      <LoginForm returnTo={returnTo} notice={notice} />
    </Stage>
  );
}
