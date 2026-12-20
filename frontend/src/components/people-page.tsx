import Link from "next/link";
import { notFound } from "next/navigation";
import { getCurrentUser, getPeople, getProfile } from "@/lib/api-server";
import { Icon } from "./icons";
import { PeopleList } from "./people-list";
import styles from "./profile.module.css";

type Props = { username: string; list: "followers" | "following" };

export async function PeoplePage({ username, list }: Props) {
  const [profile, user] = await Promise.all([getProfile(username), getCurrentUser()]);
  if (!profile) {
    notFound();
  }
  const firstPage = await getPeople(profile.username, list);
  const followers = list === "followers";
  const path = `/u/${profile.username}/${followers ? "seguidores" : "seguindo"}`;
  const isMe = user?.id === profile.id;

  return (
    <div className={styles.page}>
      <header className={styles.listHeader}>
        <Link href={`/u/${profile.username}`} aria-label={`Voltar ao perfil de ${profile.displayName}`}>
          <Icon name="back" />
        </Link>
        <div>
          <h1>{followers ? "Seguidores" : "Seguindo"}</h1>
          <small>
            {profile.displayName} · @{profile.username}
          </small>
        </div>
      </header>
      <PeopleList
        key={`${profile.id}:${list}:${user?.id}`}
        username={profile.username}
        list={list}
        firstPage={firstPage}
        userId={user?.id ?? null}
        returnTo={path}
        removable={isMe && followers}
        emptyText={
          !profile.contentVisible
            ? "Este perfil é privado. Só quem segue a pessoa vê esta lista."
            : followers
            ? isMe
              ? "Ninguém segue você ainda."
              : "Ninguém segue esta pessoa ainda."
            : isMe
              ? "Você ainda não segue ninguém."
              : "Esta pessoa ainda não segue ninguém."
        }
      />
    </div>
  );
}
