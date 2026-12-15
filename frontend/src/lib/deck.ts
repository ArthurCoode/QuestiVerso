import { DEPTH_LEVELS, type Contribution, type Deck, type DepthLevel, type Page, type Quest } from "./types";

type Reader = <T>(path: string) => Promise<T>;

export async function assembleDeck(quest: Quest, read: Reader): Promise<Deck> {
  const tops = await Promise.all(
    DEPTH_LEVELS.map(async (level) => {
      if (quest.contributionCounts[level] === 0) {
        return null;
      }
      const page = await read<Page<Contribution>>(`/api/quests/${encodeURIComponent(quest.id)}/contributions?level=${level}`);
      return page.items[0] ?? null;
    }),
  );
  const top = Object.fromEntries(DEPTH_LEVELS.map((level, index) => [level, tops[index] ?? null])) as Record<DepthLevel, Contribution | null>;
  return { quest, top };
}
