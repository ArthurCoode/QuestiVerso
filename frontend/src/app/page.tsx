import { FeedView } from "@/components/feed-view";

const NOTICES: Record<string, string> = { "quest-apagada": "Quest apagada" };

export default async function HomePage({ searchParams }: PageProps<"/">) {
  const aviso = (await searchParams).aviso;
  const notice = typeof aviso === "string" && Object.hasOwn(NOTICES, aviso) ? NOTICES[aviso] : undefined;
  return <FeedView tab="for_you" notice={notice} />;
}
