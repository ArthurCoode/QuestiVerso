import type { Metadata } from "next";
import { ExploreGrid } from "@/components/explore-grid";
import { getAreas, getQuests } from "@/lib/api-server";
import { oneOf } from "@/lib/params";

export const metadata: Metadata = { title: "Explorar" };

export default async function ExplorePage({ searchParams }: PageProps<"/explorar">) {
  const areas = await getAreas();
  const area = oneOf(
    areas.map((option) => option.slug),
    (await searchParams).area,
  );
  const firstPage = await getQuests(area);

  return (
    <>
      <h1 className="visually-hidden">Explorar quests</h1>
      <ExploreGrid key={area ?? "todas"} areas={areas} area={area} firstPage={firstPage} />
    </>
  );
}
