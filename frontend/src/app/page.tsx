import type { Metadata } from "next";
import { FeedView } from "@/components/feed-view";
import { SHARE_IMAGE } from "@/lib/site";

export const metadata: Metadata = { alternates: { canonical: "/" }, openGraph: { url: "/", images: [SHARE_IMAGE] } };

const NOTICES: Record<string, string> = { "quest-apagada": "Quest apagada", "conta-excluida": "Sua conta foi excluída. Obrigado por ter feito perguntas com a gente." };

export default async function HomePage({ searchParams }: PageProps<"/">) {
  const aviso = (await searchParams).aviso;
  const notice = typeof aviso === "string" && Object.hasOwn(NOTICES, aviso) ? NOTICES[aviso] : undefined;
  return <FeedView tab="for_you" notice={notice} />;
}
