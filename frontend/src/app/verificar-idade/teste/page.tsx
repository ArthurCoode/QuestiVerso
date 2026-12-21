import type { Metadata } from "next";
import { notFound, redirect } from "next/navigation";
import { Stage } from "@/components/stage";
import { TestAgeCheck } from "@/components/test-age-check";
import { getCurrentUser } from "@/lib/api-server";
import { loginPath, safeReturnPath } from "@/lib/params";

export const metadata: Metadata = { title: "Verificação de idade (teste)", robots: { index: false } };

export default async function TestAgeCheckPage({ searchParams }: PageProps<"/verificar-idade/teste">) {
  const params = await searchParams;
  const session = typeof params.sessao === "string" ? params.sessao : "";
  const returnTo = safeReturnPath(params.voltar);
  if (!session) {
    notFound();
  }
  const user = await getCurrentUser();
  if (!user) {
    redirect(loginPath(`/verificar-idade/teste?sessao=${encodeURIComponent(session)}&voltar=${encodeURIComponent(returnTo)}`));
  }
  return (
    <Stage art="what_if" title="Verificação de idade" lead="Escolha o resultado que o serviço de verificação devolveria.">
      <TestAgeCheck session={session} returnTo={returnTo} />
    </Stage>
  );
}
