import type { Metadata } from "next";
import { PeoplePage } from "@/components/people-page";

export const metadata: Metadata = { title: "Seguidores" };

export default async function FollowersPage({ params }: PageProps<"/u/[username]/seguidores">) {
  return <PeoplePage username={(await params).username} list="followers" />;
}
