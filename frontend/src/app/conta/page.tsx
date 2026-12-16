import type { Metadata } from "next";
import Link from "next/link";
import { redirect } from "next/navigation";
import { BlockedPeople, OtherSessionsButton, PasswordForm } from "@/components/account-security";
import security from "@/components/account-security.module.css";
import { Avatar } from "@/components/avatar";
import button from "@/components/button.module.css";
import { Icon } from "@/components/icons";
import { LogoutButton } from "@/components/logout-button";
import { ProfileForm } from "@/components/profile-form";
import { Stage } from "@/components/stage";
import { getBlockedPeople, getCurrentUser, getProfile } from "@/lib/api-server";
import { loginPath } from "@/lib/params";
import { canModerate } from "@/lib/types";
import styles from "./conta.module.css";

export const metadata: Metadata = { title: "Conta", robots: { index: false } };

export default async function AccountPage() {
  const user = await getCurrentUser();
  if (!user) {
    redirect(loginPath("/conta"));
  }
  const [profile, blocked] = await Promise.all([getProfile(user.username), getBlockedPeople()]);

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
      {canModerate(user) && (
        <Link href="/moderacao" className={`${button.button} ${button.quiet} ${security.moderation}`}>
          <Icon name="shield" />
          Painel de moderação
        </Link>
      )}
      <ProfileForm displayName={user.displayName} bio={profile?.bio ?? null} />

      <section className={security.section} aria-labelledby="seguranca-titulo">
        <h2 id="seguranca-titulo">Segurança</h2>
        <PasswordForm />
        <OtherSessionsButton />
      </section>

      <section className={security.section} aria-labelledby="bloqueados-titulo">
        <h2 id="bloqueados-titulo">Pessoas bloqueadas</h2>
        <BlockedPeople people={blocked} />
      </section>

      <LogoutButton />
    </Stage>
  );
}
