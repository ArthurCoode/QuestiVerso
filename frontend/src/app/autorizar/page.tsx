import type { Metadata } from "next";
import { GuardianConsent } from "@/components/guardian-consent";
import { Stage } from "@/components/stage";
import { getAgeCheck, getCurrentUser, getGuardianRequest } from "@/lib/api-server";

export const metadata: Metadata = { title: "Autorizar conta", robots: { index: false }, referrer: "no-referrer" };

export default async function GuardianPage({ searchParams }: PageProps<"/autorizar">) {
  const code = (await searchParams).codigo;
  const token = typeof code === "string" ? code : "";
  const [request, user] = await Promise.all([token ? getGuardianRequest(token) : null, getCurrentUser()]);
  const ageCheck = user && !user.ageVerified ? await getAgeCheck() : null;
  return (
    <Stage
      art="steelman"
      title="Autorizar conta"
      lead={
        request
          ? `${request.childName} tem menos de 18 anos e indicou você como responsável no QuestiVerso, uma rede para conversar sobre grandes perguntas.`
          : undefined
      }
    >
      <GuardianConsent
        code={token}
        request={request}
        viewer={user ? { username: user.username, ageVerified: user.ageVerified } : null}
        ageCheck={ageCheck}
      />
    </Stage>
  );
}
