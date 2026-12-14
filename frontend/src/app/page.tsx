import Link from "next/link";
import { QuestFilters } from "@/components/quest-filters";
import { QuestList } from "@/components/quest-list";
import { getAreas, getQuests } from "@/lib/api-server";
import { oneOf } from "@/lib/params";
import { QUEST_TYPES } from "@/lib/types";
import styles from "./page.module.css";

export default async function HomePage({ searchParams }: PageProps<"/">) {
  const params = await searchParams;
  const areas = await getAreas();
  const area = oneOf(areas.map((option) => option.slug), params.area);
  const type = oneOf(QUEST_TYPES, params.tipo);
  const firstPage = await getQuests({ area, type });
  const query = new URLSearchParams({ ...(area && { area }), ...(type && { type }) }).toString();

  return (
    <>
      <div className={styles.intro}>
        <h1>O universo das perguntas</h1>
        <p>Escolha uma quest e veja até onde você consegue descer.</p>
      </div>
      <QuestFilters areas={areas} area={area} type={type} />
      {firstPage.items.length > 0 ? (
        <QuestList key={`${query}:${firstPage.items[0]?.id}`} firstPage={firstPage} query={query} />
      ) : (
        <div className={styles.empty}>
          <p>Nenhuma quest por aqui ainda.</p>
          <p>
            <Link href="/nova">Crie a primeira</Link>
            {query && (
              <>
                {" ou "}
                <Link href="/">veja todas as quests</Link>
              </>
            )}
            .
          </p>
        </div>
      )}
    </>
  );
}
