import type { Metadata } from "next";
import Link from "next/link";
import { LegalPage } from "@/components/legal-page";
import { getRegistrationRules } from "@/lib/api-server";
import { legalContact } from "@/lib/legal";

export const metadata: Metadata = {
  title: "Política de Privacidade",
  description: "Quais dados o QuestiVerso guarda, por que, por quanto tempo e como você baixa, corrige ou apaga tudo.",
  alternates: { canonical: "/privacidade" },
};

export default async function PrivacyPage() {
  const { controller, email } = legalContact();
  const rules = await getRegistrationRules();
  const teens = rules.minorsEnabled;
  const contact = email ? <a href={`mailto:${email}`}>{email}</a> : <b>e-mail de contato a definir</b>;

  return (
    <LegalPage
      title="Política de Privacidade"
      lead="Como o QuestiVerso trata os seus dados pessoais, de acordo com a Lei Geral de Proteção de Dados (Lei 13.709/2018)."
      other={{ href: "/termos", label: "Termos de Uso" }}
      summary={[
        "Guardamos só o necessário para a sua conta e as suas perguntas funcionarem.",
        "E-mail, data de nascimento e senha nunca aparecem para outras pessoas.",
        "Não vendemos dados, não temos anúncios e não usamos rastreadores de terceiros.",
        <>
          Em <Link href="/configuracoes">Configurações</Link> você baixa uma cópia dos seus dados ou exclui a conta, na hora.
        </>,
      ]}
    >
      <section id="quem">
        <h2>1. Quem cuida dos seus dados</h2>
        <p>
          O controlador dos dados é <b>{controller ?? "o responsável pelo QuestiVerso (a definir)"}</b>. Para qualquer assunto sobre privacidade,
          inclusive para falar com o encarregado de dados, escreva para {contact}.
        </p>
      </section>

      <section id="dados">
        <h2>2. Quais dados guardamos</h2>
        <ul>
          <li>
            <b>Cadastro:</b> nome de exibição, username, e-mail, data de nascimento e senha. A senha é guardada embaralhada (bcrypt) e nem nós
            conseguimos lê-la.
          </li>
          <li>
            <b>Perfil:</b> bio e foto, se você quiser colocar.
          </li>
          <li>
            <b>O que você publica:</b> quests, respostas, fontes, imagens e as descrições delas, vídeos e as legendas deles, buracos de minhoca e
            o que você escreve ou desenha nos laboratórios, que fica gravado para o replay. Toda imagem é regravada e todo vídeo é convertido no
            nosso servidor, o que apaga metadados como a localização do GPS. O arquivo original do vídeo é apagado logo depois da conversão.
          </li>
          {teens && (
            <li>
              <b>Adolescentes e responsáveis:</b> quem é o responsável de cada adolescente, os limites que ele definiu, os minutos de uso por dia
              (guardados por 90 dias) e o histórico do consentimento (convite, autorização, mudanças e pausas). De quem verifica a idade,
              guardamos só o resultado: se a verificação confirmou 18 anos ou mais e quando. Documentos e fotos ficam com o serviço de
              verificação, não com o QuestiVerso.
            </li>
          )}
          <li>
            <b>Interações:</b> quem você segue, quem segue você, pedidos para seguir, o que fez você pensar, quem você bloqueou e as denúncias que
            fez.
          </li>
          <li>
            <b>Dados técnicos:</b> um cookie de sessão para manter você conectado; o endereço IP, usado na hora para limitar tentativas de
            login e de cadastro e guardado só em memória (no servidor ou no Redis que reparte esse controle entre servidores) por até uma hora; e registros de erro (página, mensagem e um código do
            pedido), sem o conteúdo do que você escreveu. Os provedores de hospedagem também podem registrar o IP de acesso por períodos
            curtos, para segurança.
          </li>
        </ul>
        <p>Não coletamos sua localização, sua lista de contatos nem dados de navegação em outros sites.</p>
      </section>

      <section id="por-que">
        <h2>3. Por que usamos e com qual base legal</h2>
        <ul>
          <li>
            <b>Para prestar o serviço</b> que você pediu ao criar a conta: entrar, publicar, responder, seguir e participar de laboratórios
            (execução de contrato, art. 7º, V).
          </li>
          {teens ? (
            <li>
              <b>Para proteger adolescentes:</b> pedir o consentimento específico e em destaque de um responsável (art. 14, §1º), confirmar a idade
              de quem autoriza, aplicar os limites que o responsável escolheu, revisar imagens e vídeos e dar prioridade a denúncias. Os dados de
              adolescentes são tratados sempre no melhor interesse deles (art. 14) e nunca são usados para publicidade ou para montar perfis de
              comportamento.
            </li>
          ) : (
            <li>
              <b>Para confirmar que você tem 18 anos ou mais</b>, porque o QuestiVerso ainda não está preparado para menores de idade (execução
              de contrato e proteção de crianças e adolescentes).
            </li>
          )}
          <li>
            <b>Para manter a comunidade segura:</b> limitar abusos, receber denúncias, moderar e corrigir erros técnicos (legítimo interesse,
            art. 7º, IX).
          </li>
          <li>
            <b>Para cumprir a lei</b> e responder a ordens de autoridades (obrigação legal, art. 7º, II).
          </li>
        </ul>
      </section>

      <section id="publico">
        <h2>4. O que é público</h2>
        <p>
          Qualquer pessoa, mesmo sem conta, vê o seu nome de exibição, username, foto, bio, número de quests, respostas e seguidores, e tudo o
          que você publica, inclusive os replays dos laboratórios. Buscadores como o Google podem mostrar essas páginas.
        </p>
        <p>
          Se você deixar o <b>perfil privado</b> em Configurações, suas quests, suas respostas e suas listas de seguidores ficam visíveis só para
          quem você aceitar, e o perfil sai dos buscadores. Seu nome, username, foto e bio continuam visíveis. Suas respostas em quests de
          outras pessoas aparecem para quem vê aquela quest.
        </p>
        <p>E-mail, data de nascimento, senha, bloqueios e denúncias são privados.</p>
      </section>

      <section id="compartilhamento">
        <h2>5. Com quem compartilhamos</h2>
        <p>
          Só com os provedores que fazem o QuestiVerso funcionar, como a hospedagem do site, a hospedagem do servidor e do banco de dados e o
          Resend, que envia os e-mails de confirmação e de troca de senha (ele recebe só o seu e-mail, o seu nome de exibição e o texto da
          mensagem), e a Cloudflare, que guarda as imagens e os vídeos no serviço R2. Eles tratam os dados em nosso nome e não podem usá-los para
          outros fins. Alguns ficam fora do Brasil, como a Vercel, o Resend e a Cloudflare, nos Estados Unidos;
          nesses casos a transferência segue as garantias do art. 33 da LGPD, como cláusulas contratuais.
        </p>
        {teens && (
          <p>
            Quem vai ser responsável por um adolescente confirma a idade num serviço parceiro de verificação. Ele recebe os dados que você
            mostrar na verificação e devolve ao QuestiVerso só o resultado.
          </p>
        )}
        <p>Também entregamos dados a autoridades quando a lei ou uma ordem judicial exigir. Nunca vendemos dados.</p>
      </section>

      <section id="cookies">
        <h2>6. Cookies</h2>
        <ul>
          <li>
            <b>SESSION:</b> mantém você conectado. Expira depois de 7 dias sem uso ou quando você sai.
          </li>
          <li>
            <b>qv_abertura:</b> lembra que você já viu a animação de abertura nesta visita.
          </li>
        </ul>
        <p>São cookies necessários para o site funcionar. Não usamos cookies de publicidade nem de análise, por isso não pedimos consentimento.</p>
        <p>
          O seu navegador também guarda, só no seu aparelho, o rascunho da quest que você está escrevendo e o caminho que você fez pelos
          buracos de minhoca. Eles não são enviados para nós e são apagados quando você publica ou cancela a quest, sai da conta ou a exclui.
        </p>
      </section>

      <section id="tempo">
        <h2>7. Por quanto tempo guardamos</h2>
        <p>Enquanto a sua conta existir. Quando você exclui a conta, na mesma hora:</p>
        <ul>
          <li>nome, username, e-mail, data de nascimento, bio e senha são trocados por valores sem significado;</li>
          <li>a foto e todas as imagens que você enviou são apagadas;</li>
          <li>suas quests e respostas saem do ar, e os laboratórios que você abriu deixam de aparecer;</li>
          <li>quem você segue, seus seguidores, bloqueios, &quot;me fez pensar&quot; e notificações são apagados;</li>
          <li>o seu login para de funcionar, e o username e o e-mail ficam livres para uma conta nova.</li>
        </ul>
        <p>
          O texto das quests e respostas fica guardado fora do ar por 30 dias, ligado a uma conta sem identificação, para apurar abusos
          denunciados e cumprir obrigações legais (art. 16). Depois disso é apagado de vez, junto com as imagens e as fontes, e o mesmo vale
          para qualquer quest ou resposta que você apagar com a conta ativa. As edições que você fez no quadro de laboratórios que abriu também
          são apagadas 30 dias depois da exclusão da conta; o que você escreveu em laboratórios abertos por outras pessoas continua no replay,
          sem o seu nome. Conteúdo ocultado pela moderação fica guardado enquanto puder ser contestado. Denúncias que você fez continuam no
          histórico da moderação, também sem o seu nome. Se quiser que algum desses textos seja apagado antes, escreva para {contact}.
        </p>
        <p>
          Avisos do sino são apagados depois de 90 dias. Links enviados por e-mail valem por 24 horas (confirmação) ou 1 hora (senha), funcionam
          uma vez e são apagados em 7 dias.
        </p>
      </section>

      <section id="direitos">
        <h2>8. Seus direitos</h2>
        <p>A LGPD (art. 18) garante que você pode, a qualquer momento:</p>
        <ul>
          <li>
            <b>saber quais dados temos e receber uma cópia</b>: em <Link href="/configuracoes">Configurações</Link>, &quot;Baixar meus dados&quot;
            gera um arquivo com tudo;
          </li>
          <li>
            <b>corrigir</b> nome, foto e bio em &quot;Editar perfil&quot;;
          </li>
          <li>
            <b>excluir a conta</b> em Configurações, sem precisar pedir a ninguém;
          </li>
          <li>
            <b>levar seus dados para outro serviço</b>: o arquivo baixado vem em JSON, um formato aberto;
          </li>
          <li>
            <b>saber com quem compartilhamos</b>, <b>se opor</b> a um tratamento e <b>pedir revisão</b> de uma decisão da moderação, escrevendo
            para {contact}.
          </li>
        </ul>
        <p>
          Respondemos pedidos por e-mail em até 15 dias. Se não ficar satisfeito, você pode reclamar à Autoridade Nacional de Proteção de Dados
          (ANPD), em <a href="https://www.gov.br/anpd">gov.br/anpd</a>.
        </p>
      </section>

      <section id="seguranca">
        <h2>9. Segurança</h2>
        <p>
          Usamos conexão criptografada (HTTPS), senhas embaralhadas, limite de tentativas de login, a opção de sair de todos os aparelhos e
          moderação. Nenhum sistema é perfeito: se acontecer um incidente que possa trazer risco a você, avisaremos você e a ANPD (art. 48).
        </p>
        <p>
          Antes de mostrar uma imagem ou um vídeo, conferimos se você pode vê-lo. Depois disso, o arquivo chega por um link temporário do R2,
          que vale por até 1 hora: quem receber esse link nesse tempo consegue abrir o arquivo, mesmo sem conta.
        </p>
      </section>

      <section id="menores">
        <h2>10. Menores de idade</h2>
        {teens ? (
          <>
            <p>
              Adolescentes de {rules.minimumAge} e 17 anos podem usar o QuestiVerso com a autorização de um responsável. O responsável pode, a
              qualquer momento, ver o que foi publicado, baixar os dados e excluir a conta pelo painel do responsável. O adolescente também
              exerce os próprios direitos em Configurações.
            </p>
            <p>
              Contas de pessoas com menos de {rules.minimumAge} anos são encerradas. Se souber de uma, avise pelo botão Denunciar ou por {contact}.
              Leia também o <Link href="/seguranca">guia de segurança</Link>.
            </p>
          </>
        ) : (
          <p>
            O QuestiVerso é só para maiores de 18 anos. Se soubermos de uma conta de alguém mais novo, ela será encerrada. Avise pelo botão
            Denunciar ou por {contact}.
          </p>
        )}
      </section>

      <section id="mudancas">
        <h2>11. Mudanças nesta política</h2>
        <p>
          Quando esta política mudar de forma importante, publicamos uma versão nova com data e pedimos que você a aceite no próximo acesso.
        </p>
      </section>
    </LegalPage>
  );
}
