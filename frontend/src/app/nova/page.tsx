import type { Metadata } from "next";
import { redirect } from "next/navigation";
import { QuestComposer } from "@/components/quest-composer";
import { getAreas, getCurrentUser, getQuest } from "@/lib/api-server";
import { loginPath } from "@/lib/params";

export const metadata: Metadata = { title: "Criar quest" };

export default async function NewQuestPage({ searchParams }: PageProps<"/nova">) {
  const { de } = await searchParams;
  const originId = typeof de === "string" ? de : undefined;
  const user = await getCurrentUser();
  if (!user) {
    redirect(loginPath(originId ? `/nova?de=${encodeURIComponent(originId)}` : "/nova"));
  }
  const origin = originId ? await getQuest(originId).catch(() => null) : null;
  return (
    <>
      <h1 className="visually-hidden">Criar quest</h1>
      <QuestComposer areas={await getAreas()} author={user} origin={origin ? { id: origin.id, title: origin.title } : undefined} />
    </>
  );
}
