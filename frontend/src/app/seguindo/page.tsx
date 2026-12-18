import type { Metadata } from "next";
import { redirect } from "next/navigation";
import { FeedView } from "@/components/feed-view";
import { getCurrentUser } from "@/lib/api-server";
import { loginPath } from "@/lib/params";

export const metadata: Metadata = { title: "Seguindo", robots: { index: false, follow: true } };

export default async function FollowingFeedPage() {
  if (!(await getCurrentUser())) {
    redirect(loginPath("/seguindo"));
  }
  return <FeedView tab="following" />;
}
