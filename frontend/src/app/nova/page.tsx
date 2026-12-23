import type { Metadata } from "next";
import { redirect } from "next/navigation";
import { NewQuestComposer } from "@/components/quest-composer";
import { getAreas, getCurrentUser, getQuest } from "@/lib/api-server";
import { loginPath, oneOf } from "@/lib/params";

export const metadata: Metadata = { title: "Criar quest", robots: { index: false } };

export default async function NewQuestPage({ searchParams }: PageProps<"/nova">) {
  const params = await searchParams;
  const originId = typeof params.de === "string" ? params.de : undefined;
  const question = typeof params.pergunta === "string" ? params.pergunta.trim().slice(0, 200) : "";
  const user = await getCurrentUser();
  if (!user) {
    const here = new URLSearchParams();
    for (const key of ["de", "pergunta", "area"]) {
      const value = params[key];
      if (typeof value === "string") {
        here.set(key, value);
      }
    }
    const query = here.toString();
    redirect(loginPath(query ? `/nova?${query}` : "/nova"));
  }
  const [areas, origin] = await Promise.all([getAreas(), originId ? getQuest(originId).catch(() => null) : null]);
  const area =
    oneOf(
      areas.map((option) => option.slug),
      params.area,
    ) ?? null;
  return (
    <>
      <h1 className="visually-hidden">Criar quest</h1>
      <NewQuestComposer
        areas={areas}
        author={user}
        origin={origin ? { id: origin.id, title: origin.title } : undefined}
        start={question ? { title: question, area } : undefined}
      />
    </>
  );
}
