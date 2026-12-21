import type { Metadata } from "next";
import Link from "next/link";
import { LegalPage } from "@/components/legal-page";
import { getRegistrationRules } from "@/lib/api-server";
import { legalContact } from "@/lib/legal";

export const metadata: Metadata = {
  title: "Segurança",
  description: "Como o QuestiVerso protege quem participa, como denunciar e o que responsáveis por adolescentes podem fazer.",
  alternates: { canonical: "/seguranca" },
};

export default async function SafetyPage() {
  const { email } = legalContact();
  const rules = await getRegistrationRules();
  const contact = email ? <a href={`mailto:${email}`}>{email}</a> : <b>e-mail de contato a definir</b>;

  return (
    <LegalPage
      title="Segurança"
      lead="Como cuidamos de quem participa do QuestiVerso e o que você pode fazer quando algo dá errado."
      other={{ href: "/termos", label: "Termos de Uso" }}
      summary={[
        "Não há mensagens privadas: as conversas acontecem nas quests e nos laboratórios, à vista da moderação.",
        "Qualquer pessoa pode denunciar. Denúncias que envolvem adolescentes vão para o topo da fila.",
        "Você pode bloquear quem quiser e deixar o perfil privado.",
        "Em perigo imediato, ligue 190.",
      ]}
    >
      <section id="denunciar">
        <h2>Como denunciar</h2>
        <p>
          Toque em <b>Denunciar</b> no menu de uma quest, de uma resposta, de um perfil ou de um laboratório e escolha o motivo. Use{" "}
          <b>“Segurança de menores”</b> sempre que algo puder colocar uma criança ou um adolescente em risco. A pessoa denunciada não sabe quem
          denunciou.
        </p>
        <p>
          Quando várias pessoas denunciam a mesma coisa, ela sai do ar até a moderação revisar. Você também pode escrever para {contact}.
        </p>
      </section>

      <section id="proteger">
        <h2>Como se proteger</h2>
        <ul>
          <li>
            <b>Bloquear</b> alguém esconde o que essa pessoa publica para você e impede que ela siga você ou entre nos seus laboratórios.
          </li>
          <li>
            <b>Perfil privado</b>: só quem você aceitar vê suas quests, suas respostas e suas listas. Ative em{" "}
            <Link href="/configuracoes#privacidade">Configurações</Link>.
          </li>
          <li>Não compartilhe telefone, endereço, escola ou senhas em quests, respostas ou laboratórios.</li>
          <li>Ninguém da equipe do QuestiVerso pede a sua senha.</li>
        </ul>
      </section>

      {rules.minorsEnabled && (
        <section id="adolescentes">
          <h2>Adolescentes</h2>
          <ul>
            <li>Sua conta é sempre privada e só publica depois que o seu responsável autoriza.</li>
            <li>Quem não conhece você não acha seu perfil na busca e não vê sua foto nem sua bio.</li>
            <li>Você só entra em laboratórios ao vivo de quem você segue, e os replays desses laboratórios não ficam públicos.</li>
            <li>Suas imagens e vídeos passam pela moderação antes de aparecer para outras pessoas.</li>
            <li>Se alguém deixar você desconfortável, bloqueie, denuncie e conte para o seu responsável ou para um adulto de confiança.</li>
          </ul>
        </section>
      )}

      {rules.minorsEnabled && (
        <section id="responsaveis">
          <h2>Responsáveis</h2>
          <p>
            No <Link href="/responsavel">painel do responsável</Link> você vê o que o adolescente publica, quanto tempo ele passa aqui e quem o
            segue. Também pode:
          </p>
          <ul>
            <li>aprovar ou recusar quem pede para seguir;</li>
            <li>definir um limite de tempo por dia, de 15 minutos a 8 horas, e um horário de descanso;</li>
            <li>pausar a conta, baixar os dados e excluir a conta.</li>
          </ul>
          <p>Converse com o adolescente sobre o que ele gosta de perguntar. O acompanhamento funciona melhor quando é combinado.</p>
        </section>
      )}

      <section id="moderacao">
        <h2>O que a moderação faz</h2>
        <p>
          A moderação revisa as denúncias, esconde o que desrespeita os <Link href="/termos">Termos de Uso</Link>, avisa ou suspende contas e
          bloqueia arquivos que nunca podem voltar. Conteúdo que envolva abuso ou exploração de crianças e adolescentes é removido, preservado
          como prova pelo tempo que a lei exige e comunicado às autoridades.
        </p>
      </section>

      <section id="ajuda">
        <h2>Onde buscar ajuda</h2>
        <ul>
          <li>
            <b>190</b>: Polícia Militar, em caso de perigo imediato.
          </li>
          <li>
            <b>Disque 100</b>: denúncias de violência contra crianças e adolescentes, de graça e sem se identificar.
          </li>
          <li>
            <b>SaferNet Brasil</b> (<a href="https://www.safernet.org.br">safernet.org.br</a>): orientação e canal de denúncia de crimes na
            internet.
          </li>
          <li>
            <b>CVV, 188</b>: apoio emocional, a qualquer hora.
          </li>
        </ul>
      </section>
    </LegalPage>
  );
}
