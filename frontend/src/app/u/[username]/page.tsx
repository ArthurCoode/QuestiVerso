import type { Metadata } from "next";
import { notFound } from "next/navigation";
import { JsonLd } from "@/components/json-ld";
import { ProfileAnswers } from "@/components/profile-answers";
import { ProfileHeader } from "@/components/profile-header";
import { ProfileQuests } from "@/components/profile-quests";
import styles from "@/components/profile.module.css";
import { getAuthorAnswers, getAuthorQuests, getCurrentUser, getProfile } from "@/lib/api-server";
import { excerpt } from "@/lib/plain-text";
import { profileGraph } from "@/lib/structured-data";

export async function generateMetadata({ params }: PageProps<"/u/[username]">): Promise<Metadata> {
  const profile = await getProfile((await params).username);
  if (!profile) {
    return { title: "Perfil não encontrado", robots: { index: false } };
  }
  const title = `${profile.displayName} (@${profile.username})`;
  const counts = `${profile.counts.quests} ${profile.counts.quests === 1 ? "quest" : "quests"}, ${profile.counts.answers} ${profile.counts.answers === 1 ? "resposta" : "respostas"} e ${profile.counts.followers} ${profile.counts.followers === 1 ? "seguidor" : "seguidores"} no QuestiVerso.`;
  const description = profile.bio ? excerpt(`${profile.bio} · ${counts}`) : `${profile.displayName}: ${counts}`;
  const path = `/u/${profile.username}`;
  const empty = profile.counts.quests + profile.counts.answers === 0;
  return {
    title,
    description,
    alternates: { canonical: path },
    robots: empty ? { index: false, follow: true } : undefined,
    openGraph: { type: "profile", url: path, title, description, username: profile.username },
    twitter: { card: "summary_large_image", title, description },
  };
}

export default async function ProfilePage({ params, searchParams }: PageProps<"/u/[username]">) {
  const [{ username }, { aba, editar }] = await Promise.all([params, searchParams]);
  const [profile, user] = await Promise.all([getProfile(username), getCurrentUser()]);
  if (!profile) {
    notFound();
  }
  const tab = aba === "respostas" ? "answers" : "quests";
  const graph = profileGraph(profile);
  const isMe = user?.id === profile.id;

  return (
    <div className={styles.page}>
      <JsonLd data={graph} />
      <ProfileHeader
        key={`${profile.id}:${user?.id}`}
        profile={profile}
        signedIn={user !== null}
        isMe={isMe}
        tab={tab}
        startEditing={editar === "1"}
      />
      {!profile.contentVisible ? (
        <div className={styles.empty}>
          <p>
            <strong>Este perfil é privado.</strong>
          </p>
          <p>Siga {profile.displayName} para ver as quests e as respostas. A pessoa decide quem aceita.</p>
        </div>
      ) : tab === "answers" ? (
        <ProfileAnswers key={profile.id} username={profile.username} firstPage={await getAuthorAnswers(profile.username)} isMe={isMe} />
      ) : (
        <ProfileQuests key={profile.id} username={profile.username} firstPage={await getAuthorQuests(profile.username)} isMe={isMe} userId={user?.id ?? null} />
      )}
    </div>
  );
}
