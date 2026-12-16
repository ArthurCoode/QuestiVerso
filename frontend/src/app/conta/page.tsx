import type { Metadata } from "next";
import Link from "next/link";
import { redirect } from "next/navigation";
import { Avatar } from "@/components/avatar";
import button from "@/components/button.module.css";
import { LogoutButton } from "@/components/logout-button";
import { ProfileForm } from "@/components/profile-form";
import { Stage } from "@/components/stage";
import { getCurrentUser, getProfile } from "@/lib/api-server";
import { loginPath } from "@/lib/params";
import styles from "./conta.module.css";

export const metadata: Metadata = { title: "Conta", robots: { index: false } };

export default async function AccountPage() {
  const user = await getCurrentUser();
  if (!user) {
    redirect(loginPath("/conta"));
  }
  const profile = await getProfile(user.username);

  return (
    <Stage art="what_if" title="Sua conta">
      <div className={styles.profile}>
        <Avatar name={user.displayName} size="large" />
        <div>
          <p className={styles.name}>{user.displayName}</p>
          <p className={styles.soft}>@{user.username}</p>
          <p className={styles.soft}>{user.email}</p>
        </div>
      </div>
      <Link href={`/u/${user.username}`} className={`${button.button} ${button.quiet}`}>
        Ver seu perfil
      </Link>
      <ProfileForm displayName={user.displayName} bio={profile?.bio ?? null} />
      <LogoutButton />
    </Stage>
  );
}
