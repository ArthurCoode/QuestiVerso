import type { Metadata } from "next";
import { notFound } from "next/navigation";
import { LabReplay } from "@/components/lab-replay";
import { LiveLab } from "@/components/live-lab";
import { ScheduledLab } from "@/components/scheduled-lab";
import { getCurrentUser, getLab } from "@/lib/api-server";
import { SHARE_IMAGE } from "@/lib/site";
import { LAB_TYPES } from "@/lib/vocabulary";

export async function generateMetadata({ params }: PageProps<"/lab/[id]">): Promise<Metadata> {
  const lab = await getLab((await params).id);
  if (!lab) {
    return { title: "Laboratório não encontrado" };
  }
  const label = { live: "Ao vivo", ended: "Replay", scheduled: "Agendado", canceled: "Cancelado" }[lab.status];
  const title = `${label}: ${lab.title ?? lab.quest.title}`;
  const description = `Laboratório de ${LAB_TYPES[lab.type].name.toLowerCase()} sobre "${lab.quest.title}" no QuestiVerso.`;
  const path = `/lab/${lab.id}`;
  return {
    title,
    description,
    alternates: { canonical: path },
    robots: lab.status === "ended" && lab.eventCount > 0 ? undefined : { index: false, follow: true },
    openGraph: { type: "website", url: path, title, description, images: [SHARE_IMAGE] },
    twitter: { card: "summary_large_image", title, description },
  };
}

export default async function LabPage({ params }: PageProps<"/lab/[id]">) {
  const [lab, user] = await Promise.all([getLab((await params).id), getCurrentUser()]);
  if (!lab) {
    notFound();
  }
  if (lab.status === "scheduled" || lab.status === "canceled") {
    return <ScheduledLab key={`${lab.id}:${lab.status}`} lab={lab} user={user} />;
  }
  if (lab.status === "live") {
    return <LiveLab key={`${lab.id}:${user?.id ?? "visitante"}`} lab={lab} user={user} socketBase={process.env.LAB_SOCKET_URL ?? null} />;
  }
  return <LabReplay key={lab.id} lab={lab} userId={user?.id ?? null} />;
}
