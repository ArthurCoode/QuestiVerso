import type { Metadata } from "next";
import { GuardianConsent } from "@/components/guardian-consent";
import { Stage } from "@/components/stage";
import { getGuardianRequest } from "@/lib/api-server";

export const metadata: Metadata = { title: "Autorizar conta", robots: { index: false }, referrer: "no-referrer" };

export default async function GuardianPage({ searchParams }: PageProps<"/autorizar">) {
  const code = (await searchParams).codigo;
  const token = typeof code === "string" ? code : "";
  const request = token ? await getGuardianRequest(token) : null;
  return (
    <Stage
      art="steelman"
      title="Autorizar conta"
      lead={request ? `${request.childName} indicou você como responsável no QuestiVerso, uma rede para conversar sobre grandes perguntas.` : undefined}
    >
      <GuardianConsent code={token} childName={request?.childName ?? null} />
    </Stage>
  );
}
