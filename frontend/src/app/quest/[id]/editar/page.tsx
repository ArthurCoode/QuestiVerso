import type { Metadata } from "next";
import { notFound, redirect } from "next/navigation";
import { QuestComposer } from "@/components/quest-composer";
import { getAreas, getCurrentUser, getQuest } from "@/lib/api-server";
import { loginPath } from "@/lib/params";

export const metadata: Metadata = { title: "Editar quest", robots: { index: false } };

export default async function EditQuestPage({ params }: PageProps<"/quest/[id]/editar">) {
  const { id } = await params;
  const [quest, user] = await Promise.all([getQuest(id), getCurrentUser()]);
  if (!user) {
    redirect(loginPath(`/quest/${id}/editar`));
  }
  if (!quest) {
    notFound();
  }
  if (quest.author.id !== user.id) {
    redirect(`/quest/${id}`);
  }
  return (
    <>
      <h1 className="visually-hidden">Editar quest</h1>
      <QuestComposer areas={await getAreas()} author={user} editing={quest} />
    </>
  );
}
