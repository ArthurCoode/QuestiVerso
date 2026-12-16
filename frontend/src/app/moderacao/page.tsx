import type { Metadata } from "next";
import { notFound, redirect } from "next/navigation";
import { ModerationPanel } from "@/components/moderation-panel";
import { getCurrentUser, getModerationHistory, getModerationQueue } from "@/lib/api-server";
import { loginPath } from "@/lib/params";
import { canModerate } from "@/lib/types";

export const metadata: Metadata = { title: "Moderação", robots: { index: false } };

export default async function ModerationPage() {
  const user = await getCurrentUser();
  if (!user) {
    redirect(loginPath("/moderacao"));
  }
  if (!canModerate(user)) {
    notFound();
  }
  const [queue, history] = await Promise.all([getModerationQueue(), getModerationHistory()]);

  return <ModerationPanel queue={queue} history={history} />;
}
