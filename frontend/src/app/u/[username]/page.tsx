import type { Metadata } from "next";
import { notFound } from "next/navigation";
import { ProfileAnswers } from "@/components/profile-answers";
import { ProfileHeader } from "@/components/profile-header";
import { ProfileQuests } from "@/components/profile-quests";
import styles from "@/components/profile.module.css";
import { getAuthorAnswers, getAuthorQuests, getCurrentUser, getProfile } from "@/lib/api-server";

export async function generateMetadata({ params }: PageProps<"/u/[username]">): Promise<Metadata> {
  const profile = await getProfile((await params).username);
  if (!profile) {
    return { title: "Perfil não encontrado" };
  }
  const title = `${profile.displayName} (@${profile.username})`;
  const description = profile.bio ?? `Quests e respostas de ${profile.displayName} no QuestiVerso.`;
  return { title, description, openGraph: { title, description, type: "profile" } };
}

export default async function ProfilePage({ params, searchParams }: PageProps<"/u/[username]">) {
  const [{ username }, { aba, editar }] = await Promise.all([params, searchParams]);
  const [profile, user] = await Promise.all([getProfile(username), getCurrentUser()]);
  if (!profile) {
    notFound();
  }
  const tab = aba === "respostas" ? "answers" : "quests";
  const isMe = user?.id === profile.id;

  return (
    <div className={styles.page}>
      <ProfileHeader
        key={`${profile.id}:${user?.id}`}
        profile={profile}
        signedIn={user !== null}
        isMe={isMe}
        tab={tab}
        startEditing={editar === "1"}
      />
      {tab === "answers" ? (
        <ProfileAnswers key={profile.id} username={profile.username} firstPage={await getAuthorAnswers(profile.username)} isMe={isMe} />
      ) : (
        <ProfileQuests key={profile.id} username={profile.username} firstPage={await getAuthorQuests(profile.username)} isMe={isMe} userId={user?.id ?? null} />
      )}
    </div>
  );
}
