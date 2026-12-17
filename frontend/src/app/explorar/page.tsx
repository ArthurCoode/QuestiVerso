import type { Metadata } from "next";
import { redirect } from "next/navigation";
import { ExploreGrid } from "@/components/explore-grid";
import { getAreas, getCurrentUser, getQuests } from "@/lib/api-server";
import { oneOf } from "@/lib/params";

export const metadata: Metadata = { title: "Explorar" };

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
