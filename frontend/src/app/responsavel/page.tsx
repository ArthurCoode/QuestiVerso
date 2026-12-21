import type { Metadata } from "next";
import Link from "next/link";
import { redirect } from "next/navigation";
import { AgeCheckButton } from "@/components/age-check-button";
import { Avatar } from "@/components/avatar";
import { Icon } from "@/components/icons";
import styles from "@/components/guardian.module.css";
import { getAgeCheck, getCurrentUser, getGuardedMinors } from "@/lib/api-server";
import { minutesLabel } from "@/lib/guardian";
import { loginPath } from "@/lib/params";
import page from "../configuracoes/configuracoes.module.css";

export const metadata: Metadata = { title: "Painel do responsável", robots: { index: false } };

export default async function GuardianHomePage() {
  const user = await getCurrentUser();
  if (!user) {
    redirect(loginPath("/responsavel"));
  }
  const [minors, ageCheck] = await Promise.all([user.guardian ? getGuardedMinors() : Promise.resolve([]), user.ageVerified ? null : getAgeCheck()]);

  return (
    <div className={page.page}>
      <header className={page.bar}>
        <Link href="/configuracoes" className={page.icon} aria-label="Voltar às configurações">
          <Icon name="back" />
        </Link>
        <h1>Painel do responsável</h1>
      </header>

      <section className={page.section} aria-labelledby="contas-titulo">
        <h2 id="contas-titulo">Contas que você acompanha</h2>
        {minors.length === 0 ? (
          <p className={page.soft}>
            Quando um adolescente indicar você como responsável, você recebe um e-mail com um link. Depois de autorizar, a conta aparece aqui.
          </p>
        ) : (
          minors.map((minor) => (
            <Link key={minor.username} href={`/responsavel/${minor.username}`} className={styles.minor}>
              <Avatar name={minor.displayName} src={minor.avatar} />
              <span>
                <b>{minor.displayName}</b>
                <small>
                  @{minor.username} · {minor.age} anos · hoje {minutesLabel(minor.usedMinutesToday)}
                  {minor.pendingRequests > 0 ? ` · ${minor.pendingRequests} pedido(s) para seguir` : ""}
                </small>
                {minor.suspended && <em className={styles.paused}>Pausada</em>}
              </span>
              <Icon name="right" />
            </Link>
          ))
        )}
      </section>

      {!user.ageVerified && (
        <section className={page.section} aria-labelledby="idade-titulo">
          <h2 id="idade-titulo">Sua idade</h2>
          <p className={page.soft}>Para ser responsável por alguém, confirme que você tem 18 anos ou mais. Guardamos só o resultado da verificação.</p>
          {ageCheck?.available ? <AgeCheckButton returnTo="/responsavel" /> : <p className={page.soft}>A verificação de idade ainda não está disponível.</p>}
        </section>
      )}

      <section className={page.section} aria-labelledby="ajuda-titulo">
        <h2 id="ajuda-titulo">Como funciona</h2>
        <p className={page.soft}>
          Contas de adolescentes são privadas, não aparecem na busca para quem não conhecem e não têm mensagens privadas. Leia o{" "}
          <Link href="/seguranca">guia de segurança</Link> para saber o que você pode ajustar.
        </p>
      </section>
    </div>
  );
}
