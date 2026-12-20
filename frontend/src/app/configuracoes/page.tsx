import type { Metadata } from "next";
import Link from "next/link";
import { redirect } from "next/navigation";
import { BlockedPeople, OtherSessionsButton, PasswordForm } from "@/components/account-security";
import { Icon } from "@/components/icons";
import { LogoutButton } from "@/components/logout-button";
import { DeleteAccount, DownloadData } from "@/components/privacy-settings";
import { NotificationSettings } from "@/components/notification-settings";
import { PrivateProfileSetting } from "@/components/private-profile-setting";
import { getBlockedPeople, getCurrentUser, getNotificationSettings } from "@/lib/api-server";
import { loginPath } from "@/lib/params";
import { canModerate } from "@/lib/types";
import styles from "./configuracoes.module.css";

export const metadata: Metadata = { title: "Configurações", robots: { index: false } };

export default async function SettingsPage() {
  const user = await getCurrentUser();
  if (!user) {
    redirect(loginPath("/configuracoes"));
  }
  const [blocked, settings] = await Promise.all([getBlockedPeople(), getNotificationSettings()]);
  const profile = `/u/${user.username}`;

  return (
    <div className={styles.page}>
      <header className={styles.bar}>
        <Link href={profile} className={styles.icon} aria-label="Voltar ao perfil">
          <Icon name="back" />
        </Link>
        <h1>Configurações</h1>
      </header>

      <section className={styles.section} aria-labelledby="conta-titulo">
        <h2 id="conta-titulo">Conta</h2>
        <Link href={`${profile}?editar=1`} className={styles.link}>
          <Icon name="person" />
          <span>
            Editar perfil
            <small>Nome, foto e bio</small>
          </span>
          <Icon name="right" />
        </Link>
        <p className={styles.soft}>
          Você entra com <b>{user.email}</b>
          {user.emailVerified ? " · confirmado" : " · ainda não confirmado"}
        </p>
        {canModerate(user) && (
          <Link href="/moderacao" className={styles.link}>
            <Icon name="shield" />
            <span>
              Painel de moderação
              <small>{user.role === "admin" ? "Denúncias, histórico e equipe" : "Denúncias e histórico"}</small>
            </span>
            <Icon name="right" />
          </Link>
        )}
      </section>

      <section id="privacidade" className={styles.section} aria-labelledby="privacidade-titulo">
        <h2 id="privacidade-titulo">Quem vê seu perfil</h2>
        <PrivateProfileSetting initial={user.privateProfile} locked={user.guardianPending} />
      </section>

      <section className={styles.section} aria-labelledby="seguranca-titulo">
        <h2 id="seguranca-titulo">Segurança</h2>
        <PasswordForm />
        <OtherSessionsButton />
      </section>

      <section id="avisos" className={styles.section} aria-labelledby="avisos-titulo">
        <h2 id="avisos-titulo">Avisos</h2>
        <NotificationSettings muted={settings.muted} />
      </section>

      <section className={styles.section} aria-labelledby="bloqueados-titulo">
        <h2 id="bloqueados-titulo">Pessoas bloqueadas</h2>
        <BlockedPeople people={blocked} />
      </section>

      <section id="seus-dados" className={styles.section} aria-labelledby="dados-titulo">
        <h2 id="dados-titulo">Seus dados e privacidade</h2>
        <DownloadData />
        <DeleteAccount />
        <p className={styles.soft}>
          Leia os <Link href="/termos">Termos de Uso</Link> e a <Link href="/privacidade">Política de Privacidade</Link>.
        </p>
      </section>

      <section className={styles.section}>
        <LogoutButton />
      </section>
    </div>
  );
}
