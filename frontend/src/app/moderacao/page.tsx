import type { Metadata } from "next";
import { notFound, redirect } from "next/navigation";
import { ModerationPanel } from "@/components/moderation-panel";
import { getCurrentUser, getDailyPlan, getMediaReview, getModerationHistory, getModerationQueue, getSiteSettings, getTeam } from "@/lib/api-server";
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
  const [queue, history, team, plan, media, settings] = await Promise.all([
    getModerationQueue(),
    getModerationHistory(),
    user.role === "admin" ? getTeam() : Promise.resolve(null),
    getDailyPlan(),
    getMediaReview(),
    user.role === "admin" ? getSiteSettings() : Promise.resolve(null),
  ]);

  return <ModerationPanel queue={queue} history={history} team={team} plan={plan} media={media} settings={settings} />;
}
