import type { Metadata } from "next";
import Link from "next/link";
import { LegalPage } from "@/components/legal-page";
import { getRegistrationRules } from "@/lib/api-server";
import { legalContact } from "@/lib/legal";

export const metadata: Metadata = {
  title: "Termos de Uso",
  description: "As regras para usar o QuestiVerso: quem pode participar, o que pode ser publicado, como funciona a moderação.",
  alternates: { canonical: "/termos" },
};

export default async function TermsPage() {
  const { controller, email } = legalContact();
  const rules = await getRegistrationRules();
  const teens = rules.minorsEnabled;
  const contact = email ? <a href={`mailto:${email}`}>{email}</a> : <b>e-mail de contato a definir</b>;

  return (
    <LegalPage
      title="Termos de Uso"
      lead="As regras do QuestiVerso, um lugar para fazer grandes perguntas e respondê-las da Superfície ao Abismo."
      other={{ href: "/privacidade", label: "Política de Privacidade" }}
      summary={[
        teens
          ? `Para maiores de 18 anos e para adolescentes de ${rules.minimumAge} e 17 anos com um responsável, uma conta por pessoa.`
          : "Só para maiores de 18 anos, uma conta por pessoa.",
        "O que você publica continua seu; você nos autoriza a mostrar isso no QuestiVerso.",
        "Discordar é bem-vindo; atacar pessoas, não.",
        "Você pode sair e apagar a conta quando quiser.",
      ]}
    >
      <section id="aceite">
        <h2>1. Aceite</h2>
        <p>
          Estes termos são um acordo entre você e <b>{controller ?? "o responsável pelo QuestiVerso (a definir)"}</b>. Ao criar uma conta você
          concorda com eles e com a <Link href="/privacidade">Política de Privacidade</Link>. Se não concordar, não crie a conta. Para ler o
          QuestiVerso sem conta, valem as mesmas regras de uso.
        </p>
      </section>

      <section id="quem-pode">
        <h2>2. Quem pode usar</h2>
        <ul>
          {teens ? (
            <li>
              Pessoas com 18 anos ou mais e adolescentes de {rules.minimumAge} e 17 anos com a autorização de um responsável. Contas de pessoas
              mais novas são encerradas.
            </li>
          ) : (
            <li>Pessoas com 18 anos ou mais. Contas de menores de idade são encerradas.</li>
          )}
          <li>Uma conta por pessoa, com dados verdadeiros. Não crie contas para se passar por outra pessoa ou para burlar uma suspensão.</li>
          <li>
            O QuestiVerso está em lançamento fechado: funcionalidades podem mudar, aparecer ou sair, e avisaremos quando algo importante mudar.
          </li>
        </ul>
        {teens && (
          <>
            <h3 id="adolescentes">Adolescentes e responsáveis</h3>
            <ul>
              <li>
                A conta de um adolescente só publica depois que um responsável autoriza. O responsável usa a própria conta do QuestiVerso e
                confirma que tem 18 anos ou mais por um serviço de verificação de idade.
              </li>
              <li>
                A conta do adolescente é sempre privada, não aparece na busca para quem ele não conhece, não recebe mensagens privadas e não
                mostra a foto e a bio para desconhecidos. Imagens e vídeos dele passam pela moderação antes de aparecer.
              </li>
              <li>
                O responsável pode aprovar novos seguidores, definir um limite de tempo por dia e um horário de descanso, pausar a conta, baixar
                os dados e excluir a conta. Ele vê o que o adolescente publica, mas não o que ele só lê.
              </li>
              <li>
                O responsável se compromete a usar o painel só para acompanhar o adolescente e a não publicar pela conta dele. O vínculo termina
                sozinho quando o adolescente faz 18 anos.
              </li>
              <li>
                Denúncias que envolvem adolescentes têm prioridade na moderação. Veja o <Link href="/seguranca">guia de segurança</Link>.
              </li>
            </ul>
          </>
        )}
      </section>

      <section id="conta">
        <h2>3. Sua conta</h2>
        <p>
          Você é responsável pelo que acontece na sua conta. Use uma senha só sua e, se suspeitar de acesso indevido, troque a senha e use
          &quot;Sair dos outros aparelhos&quot; em <Link href="/configuracoes">Configurações</Link>.
        </p>
      </section>

      <section id="conteudo">
        <h2>4. O que você publica</h2>
        <ul>
          <li>
            Quests, respostas, imagens e tudo o mais que você publica continuam sendo <b>seus</b>.
          </li>
          <li>
            Para o QuestiVerso funcionar, você nos dá uma autorização gratuita, mundial e não exclusiva para guardar, exibir, reproduzir e
            adaptar o formato desse conteúdo (por exemplo, diminuir uma imagem ou gerar a prévia de compartilhamento) enquanto ele estiver
            publicado.
          </li>
          <li>
            Laboratórios são feitos em grupo: ao escrever ou desenhar no quadro, você aceita que isso faça parte do replay que todos podem ver e
            continuar.
          </li>
          <li>
            Publique só o que você tem direito de publicar. Cite as fontes e respeite os direitos autorais de outras pessoas.
          </li>
          <li>
            Respostas são opiniões e explicações de pessoas da comunidade. Elas não substituem orientação médica, jurídica, financeira ou de outro
            profissional.
          </li>
        </ul>
      </section>

      <section id="regras">
        <h2>5. Regras de convivência</h2>
        <p>Não é permitido publicar ou fazer:</p>
        <ul>
          <li>assédio, ameaças, humilhação ou perseguição a alguém;</li>
          <li>discurso de ódio ou discriminação por raça, cor, etnia, religião, origem, gênero, orientação sexual, deficiência ou idade;</li>
          <li>conteúdo sexual ou violento explícito;</li>
          <li>
            qualquer conteúdo que sexualize ou coloque em risco crianças e adolescentes. Isso leva à exclusão imediata e à comunicação às
            autoridades;
          </li>
          <li>conteúdo ilegal, golpes, spam ou propaganda repetitiva;</li>
          <li>informação falsa apresentada como fato e que possa causar dano, como em temas de saúde;</li>
          <li>dados pessoais de outras pessoas sem autorização;</li>
          <li>
            tentativas de invadir, sobrecarregar ou automatizar o uso do QuestiVerso, ou de coletar dados de outras pessoas em massa.
          </li>
        </ul>
      </section>

      <section id="moderacao">
        <h2>6. Moderação</h2>
        <ul>
          <li>Qualquer pessoa pode denunciar quests, respostas, perfis e laboratórios pelo menu &quot;⋯&quot;.</li>
          <li>Quando três pessoas diferentes denunciam o mesmo conteúdo, ele sai do ar até a moderação revisar.</li>
          <li>
            A moderação pode ocultar conteúdo, encerrar laboratórios, avisar, suspender por um tempo ou suspender de vez quem desrespeitar estes
            termos. Você recebe um aviso quando isso acontecer com algo seu.
          </li>
          <li>
            Se achar que a decisão foi injusta, escreva para {contact} explicando o motivo, e uma pessoa vai revisar.
          </li>
        </ul>
      </section>

      <section id="servico">
        <h2>7. O serviço</h2>
        <p>
          O QuestiVerso é gratuito e oferecido como está. Trabalhamos para que ele fique sempre no ar e seguro, mas podem acontecer falhas,
          manutenções e perda de dados recentes. Guarde uma cópia do que for importante para você.
        </p>
        <p>
          Respondemos pelo serviço nos limites da lei brasileira. Pelo conteúdo publicado por outras pessoas, a responsabilidade segue o Marco
          Civil da Internet (Lei 12.965/2014).
        </p>
      </section>

      <section id="encerramento">
        <h2>8. Encerramento</h2>
        <p>
          Você pode excluir sua conta a qualquer momento em <Link href="/configuracoes">Configurações</Link>. O que acontece com os seus dados
          está na <Link href="/privacidade#tempo">Política de Privacidade</Link>. Podemos suspender ou encerrar contas que desrespeitem estes
          termos.
        </p>
      </section>

      <section id="mudancas">
        <h2>9. Mudanças nestes termos</h2>
        <p>
          Se estes termos mudarem de forma importante, publicamos uma versão nova com data e pedimos que você a aceite no próximo acesso. Se não
          concordar, você pode excluir a conta.
        </p>
      </section>

      <section id="lei">
        <h2>10. Lei e contato</h2>
        <p>
          Estes termos seguem as leis do Brasil. Eventuais disputas podem ser levadas ao foro da sua cidade. Dúvidas, pedidos e contestações:{" "}
          {contact}.
        </p>
      </section>
    </LegalPage>
  );
}
