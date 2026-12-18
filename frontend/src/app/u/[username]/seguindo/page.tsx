import type { Metadata } from "next";
import { PeoplePage } from "@/components/people-page";

export const metadata: Metadata = { title: "Seguindo", robots: { index: false, follow: true } };

export default async function FollowingPage({ params }: PageProps<"/u/[username]/seguindo">) {
  return <PeoplePage username={(await params).username} list="following" />;
}
