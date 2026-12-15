import type { Metadata } from "next";
import { redirect } from "next/navigation";
import { QuestComposer } from "@/components/quest-composer";
import { getAreas, getCurrentUser } from "@/lib/api-server";
import { loginPath } from "@/lib/params";

export const metadata: Metadata = { title: "Criar quest" };

export default async function NewQuestPage() {
  if (!(await getCurrentUser())) {
    redirect(loginPath("/nova"));
  }
  return (
    <>
      <h1 className="visually-hidden">Criar quest</h1>
      <QuestComposer areas={await getAreas()} />
    </>
  );
}
