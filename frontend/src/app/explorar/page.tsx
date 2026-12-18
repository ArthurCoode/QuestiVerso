import type { Metadata } from "next";
import { SHARE_IMAGE } from "@/lib/site";
import { redirect } from "next/navigation";
import { ExploreGrid } from "@/components/explore-grid";
import { getAreas, getCurrentUser, getQuests } from "@/lib/api-server";
import { oneOf } from "@/lib/params";

const AREA_LEADS: Record<string, string> = {
  universo: "galáxias, buracos negros, o Big Bang e o que existe além do que vemos",
  materia: "átomos, partículas, energia e do que tudo é feito",
  tempo: "relatividade, entropia, relógios e por que o tempo só anda para frente",
  mente: "consciência, memória, percepção e como o cérebro pensa",
  matematica: "infinitos, paradoxos, probabilidade e a lógica por trás dos números",
  "historia-ciencia": "as descobertas, os erros e as pessoas que mudaram a ciência",
};

export async function generateMetadata({ searchParams }: PageProps<"/explorar">): Promise<Metadata> {
  const [params, areas] = await Promise.all([searchParams, getAreas()]);
  const area = areas.find((option) => option.slug === params.area);
  const searching = typeof params.busca === "string" && params.busca.trim() !== "";
  if (area) {
    const title = `Perguntas sobre ${area.name}`;
    const description = `Quests sobre ${AREA_LEADS[area.slug] ?? area.name.toLowerCase()}, respondidas da Superfície ao Abismo no QuestiVerso.`;
    const path = `/explorar?area=${area.slug}`;
    return { title, description, alternates: { canonical: path }, openGraph: { url: path, title, description, images: [SHARE_IMAGE] }, robots: searching ? { index: false, follow: true } : undefined };
  }
  const description = "Explore grandes perguntas de universo, matéria, tempo, mente, matemática e história da ciência, e encontre pessoas curiosas como você.";
  return {
    title: "Explorar perguntas e pessoas",
    description,
    alternates: { canonical: "/explorar" },
    openGraph: { url: "/explorar", title: "Explorar perguntas e pessoas", description, images: [SHARE_IMAGE] },
    robots: searching ? { index: false, follow: true } : undefined,
  };
}

export default async function ExplorePage({ searchParams }: PageProps<"/explorar">) {
  const [areas, params, user] = await Promise.all([getAreas(), searchParams, getCurrentUser()]);
  const area = oneOf(
    areas.map((option) => option.slug),
    params.area,
  );
  const search = typeof params.busca === "string" ? params.busca.slice(0, 60) : "";
  if (params.area !== undefined && !area) {
    redirect(search ? `/explorar?busca=${encodeURIComponent(search)}` : "/explorar");
  }
  const firstPage = await getQuests(area);

  return (
    <>
      <h1 className="visually-hidden">Explorar quests e pessoas</h1>
      <ExploreGrid key={area ?? "todas"} areas={areas} area={area} firstPage={firstPage} userId={user?.id ?? null} initialSearch={search} />
    </>
  );
}
