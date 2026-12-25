<div align="center">

# QuestiVerso

**A rede social das mentes curiosas: em vez de posts, grandes perguntas. Cada quest é uma página viva, com respostas em quatro níveis de profundidade, ligações entre perguntas e laboratórios ao vivo para pensar em grupo.**

[![CI](https://github.com/ArthurCoode/QuestiVerso/actions/workflows/ci.yml/badge.svg)](https://github.com/ArthurCoode/QuestiVerso/actions/workflows/ci.yml)

Java 25 · Spring Boot 4 · PostgreSQL 18 · Flyway · WebSocket · Redis · Next.js 16 · React 19 · TypeScript · Playwright · Docker

<img src=".github/imagens/feed.png" alt="Feed do QuestiVerso no computador: menu lateral, áreas no topo e cartões de quests com tipo, prévia da melhor resposta, barra de níveis respondidos e os botões Me fez pensar e Descer na toca" width="900">

</div>

---

## Sumário

1. [O que é o QuestiVerso](#1-o-que-é-o-questiverso)
2. [Destaques](#2-destaques)
3. [Telas](#3-telas)
4. [Arquitetura](#4-arquitetura)
5. [Como uma quest funciona](#5-como-uma-quest-funciona)
6. [Segurança, moderação e privacidade](#6-segurança-moderação-e-privacidade)
7. [Stack](#7-stack)
8. [Como rodar](#8-como-rodar)
9. [Testes](#9-testes)
10. [CI](#10-ci)
11. [Variáveis de ambiente](#11-variáveis-de-ambiente)
12. [Estrutura do repositório](#12-estrutura-do-repositório)
13. [Limitações conhecidas](#13-limitações-conhecidas)
14. [Histórico do projeto](#14-histórico-do-projeto)

---

## 1. O que é o QuestiVerso

O nome junta *quaestio* (latim para "pergunta, investigação") e "verso", de universo. No QuestiVerso o conteúdo é o
**pensamento**: o feed mostra perguntas, paradoxos, experimentos mentais e as respostas de pessoas reais, com cara
de rede social (feed vertical, cartões, curtir, seguir, avisos) e o ritmo de quem quer entender.

Três princípios guiam o produto:

1. **A pergunta é o centro.** Cada quest tem página própria, que melhora com o tempo.
2. **Profundidade, não tempo de tela.** O que sobe é o que fez pensar ("Me fez pensar"), não o que prende.
3. **Feito por humanos.** O valor está no raciocínio de pessoas reais, com fontes quando a conversa aprofunda.

A mesma pergunta recebe quem nunca estudou física e quem já sabe tudo: as respostas ficam em quatro níveis, da
**Superfície** (com analogias) ao **Abismo** (para especialistas, com fontes obrigatórias).

> [!IMPORTANT]
> **Projeto em preparação para o lançamento.** O código está completo e testado; falta colocar no ar (hospedagem,
> domínio e e-mail de produção). O cadastro de menores de 18 anos existe, mas fica desligado até a revisão jurídica.

## 2. Destaques

|                                        |                                                                                                                                                                                                                                         |
| -------------------------------------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| **Conversa ao vivo que o servidor confere** | O laboratório é um chat por WebSocket. O navegador só manda pedidos (`say`, `delete`, `think`, `pin`); o servidor confere permissão, tamanho e e-mail confirmado, gera o id, grava o evento com o autor tirado da sessão e devolve a todos. Ninguém escreve no nome de outra pessoa. |
| **Replay de qualquer conversa**        | Todo evento do laboratório é gravado em ordem (`lab_events`). A mesma função monta a conversa no servidor (Java) e no navegador (TypeScript): o replay toca no tempo original, "Voltar a conversa" grava um evento `revert` e "Continuar daqui" abre uma sala nova a partir daquele ponto. |
| **Várias instâncias sem perder mensagem** | Com `REDIS_URL`, as salas conversam entre instâncias pelo canal `qv:labs`, com presença remota e reenvio do número do evento em caso de corrida. Sem Redis, tudo funciona numa instância só. |
| **Níveis de profundidade**             | Superfície, Órbita, Mergulho e Abismo. Fontes obrigatórias nos dois últimos. O cartão do feed mostra quantos níveis já têm resposta e a melhor de cada um.                                                                              |
| **Buracos de minhoca**                 | Quests ligam-se umas às outras ("Leva a", "Relacionada", "Antes, entenda"), formando um grafo navegável com consultas recursivas no PostgreSQL.                                                                                          |
| **Interruptores para emergências**     | A administração liga e desliga laboratórios ao vivo, cadastro, envio de vídeos e a revisão de toda mídia antes de aparecer, sem reiniciar nada. Cada mudança fica registrada com quem mudou e quando.                                       |
| **Mídia que passa pela moderação**     | Imagens sem metadados, vídeos convertidos com ffmpeg para MP4 H.264, links assinados do Cloudflare R2 e bloqueio de arquivo por SHA-256. O servidor só entrega o que foi aprovado.                                                         |
| **Leve para um servidor pequeno**      | Virtual threads, até 5 conexões com o banco, cache de 30 s da situação da conta, uma conversão de vídeo por vez com prioridade baixa e arquivos servidos direto do R2.                                                                     |
| **Observabilidade pronta**             | Painel do Grafana com 38 painéis e 14 alertas por e-mail (site fora do ar, erros 5xx, backup atrasado, denúncia esperando a moderação), código de pedido em toda resposta e logs em JSON.                                                 |
| **LGPD e ECA Digital desde o começo**  | Aceite de termos com versão, exportar dados, excluir conta, faxina de textos apagados, perfil privado, painel do responsável com limite de tempo e menores invisíveis para desconhecidos.                                               |

## 3. Telas

<table>
  <tr>
    <td width="33%"><img src=".github/imagens/quest.png" alt="Página de uma quest no celular: título, contexto, tipo Paradoxo, áreas, botão Laboratórios e as abas Superfície, Órbita, Mergulho e Abismo com as respostas"></td>
    <td width="33%"><img src=".github/imagens/laboratorio.png" alt="Laboratório ao vivo no celular: três pessoas conversando, uma mensagem fixada, uma fórmula renderizada e o aviso de que alguém está digitando"></td>
    <td width="33%"><img src=".github/imagens/explorar.png" alt="Explorar no celular: grade de quests com arte por tipo e filtro por área"></td>
  </tr>
  <tr>
    <td align="center"><b>Quest</b>: respostas por nível de profundidade</td>
    <td align="center"><b>Laboratório</b>: conversa ao vivo com replay</td>
    <td align="center"><b>Explorar</b>: quests por área</td>
  </tr>
  <tr>
    <td><img src=".github/imagens/perfil.png" alt="Perfil de Ana Lima no celular: seguidores, seguindo e as quests publicadas"></td>
    <td colspan="2"><img src=".github/imagens/moderacao.png" alt="Aba Equipe da moderação no computador: interruptores de laboratórios ao vivo, cadastro aberto, vídeos e revisar toda mídia, e a lista da equipe"></td>
  </tr>
  <tr>
    <td align="center"><b>Perfil</b>: seguir e acompanhar</td>
    <td colspan="2" align="center"><b>Moderação</b>: interruptores do site e equipe</td>
  </tr>
</table>

> As telas usam dados fictícios criados pelos testes de navegador.

## 4. Arquitetura

```mermaid
flowchart LR
    U[Navegador] -->|HTTPS| FE["Next.js<br/>(páginas no servidor + proxy /api)"]
    U <-->|WebSocket do laboratório| API
    FE -->|REST com o cookie de sessão<br/>e o IP real assinado| API["Spring Boot<br/>(monólito modular)"]

    API --> PG[(PostgreSQL 18<br/>Flyway V1 a V25)]
    API <-->|"qv:labs, limites por IP<br/>(opcional)"| RD[(Redis)]
    API -->|links assinados| R2[(Cloudflare R2<br/>imagens, vídeos, backup)]
    API -->|ffmpeg| VP[Conversão de vídeo]
    API -->|Resend| M[E-mail]
    PR[Prometheus + Blackbox] -->|métricas com token| API
    PR --> GF[Grafana<br/>painel e alertas]
```

**Monólito modular.** Um único deploy do Spring Boot, dividido por assunto em `backend/src/main/java/com/questiverso/`:
`auth`, `user`, `quest`, `contribution`, `link`, `feed`, `profile`, `lab`, `ritual`, `notification`, `moderation`,
`block`, `media`, `video`, `storage`, `guardian`, `privacy`, `settings`, `seo`, `mail`, `scale`, `system` e `config`.

**Decisões técnicas:**

- **O navegador só fala com o Next.** O Next repassa `/api/*` para o Spring na mesma origem, sem CORS, e assina o IP
  real com `PROXY_SECRET`; o backend só confia no IP com o segredo certo.
- **Sessão no banco (Spring Session JDBC) e CSRF por token.** O mesmo cookie autentica o WebSocket do laboratório.
- **Eventos JSON em vez de CRDT.** O laboratório começou com Yjs e virou um chat com eventos conferidos pelo servidor:
  menos bytes no navegador, regras de permissão no lugar certo e replay simples de reproduzir.
- **PostgreSQL para tudo no início.** Busca sem acentos (`qv_fold`), grafo de buracos de minhoca com consultas
  recursivas e visibilidade de perfis privados e menores numa função do banco (`qv_visible_to`).
- **Peças opcionais.** Sem R2, imagens ficam no banco; sem Redis, tudo fica na memória de uma instância; sem Resend,
  o e-mail aparece no log. Dá para rodar com só o PostgreSQL.

## 5. Como uma quest funciona

1. **Perguntar.** Título de 10 a 200 caracteres, contexto opcional (com fórmulas em `$...$`), um de sete tipos (Como e
   por quê, Paradoxo, E se...?, Contrafactual, O que quebraria, Defenda a teoria errada, Fronteira), de 1 a 3 áreas,
   imagem ou vídeo.
2. **Responder num nível.** Cada resposta escolhe o nível e o ângulo (física, matemática, filosofia, história,
   analogia, simulação). Mergulho e Abismo pedem fontes. As respostas sobem por "Me fez pensar".
3. **Ligar perguntas.** Buracos de minhoca levam de uma quest a outra; o feed e a página da quest mostram o caminho.
4. **Pensar ao vivo.** Quem abre um laboratório (Explorar, Debater, Construir ou Resolver) pode agendá-lo; quem segue
   recebe aviso. Até 20 pessoas escrevem e até 200 assistem. Encerrado, o replay vira cartão no feed.
5. **Voltar sempre.** Pergunta do dia, resposta mais pensada da semana, avisos agrupados e feed "Seguindo".

```json
{ "t": "say", "text": "Então a memória só funciona no sentido em que a entropia cresce", "reply": "0193f..." }
{ "t": "say", "id": "0193f...", "by": "a1b2...", "text": "Então a memória...", "reply": "0193f..." }
```

O primeiro é o pedido que sai do navegador; o segundo é o evento que o servidor grava e transmite.

## 6. Segurança, moderação e privacidade

| Tema              | Como funciona                                                                                                                                  |
| ----------------- | ---------------------------------------------------------------------------------------------------------------------------------------------- |
| **Contas**        | Senha de 10 caracteres a 72 bytes, confirmação de e-mail para publicar, "Esqueci a senha" com link de 1 hora, limite de cadastros e de erros de login por IP |
| **Denúncias**     | Três denúncias de pessoas diferentes tiram o conteúdo do ar até a revisão. Fila em `/moderacao`, com as que envolvem adolescentes no topo e histórico de cada ação |
| **Alertas**       | E-mail na primeira denúncia aberta, repetido a cada 4 horas até a fila esvaziar; alerta crítico para denúncia envolvendo adolescente sem resposta em 24 horas |
| **Mídia**         | Revisão de toda imagem e vídeo antes de aparecer (ligada por padrão), bloqueio por impressão digital e remoção pela moderação                       |
| **Interruptores** | Laboratórios ao vivo, cadastro, vídeos e revisão de mídia, só para a administração, com histórico em `site_setting_changes`                       |
| **Privacidade**   | Termos e Política versionados, exportação em JSON, exclusão de conta com a senha, perfil privado com pedidos para seguir                          |
| **Menores**       | Atrás de `MINORS_ENABLED`: autorização do responsável com verificação de idade, painel com limites diários e de descanso, conta sempre privada        |
| **Produção**      | O perfil `prod` não sobe sem `SITE_URL` em https, `PROXY_SECRET`, chave do e-mail, token das métricas e armazenamento; backup diário do banco com conferência |

## 7. Stack

| Camada          | Tecnologias                                                                                        |
| --------------- | -------------------------------------------------------------------------------------------------- |
| Backend         | Java 25, Spring Boot 4.2 (Web MVC, Security, Session JDBC, WebSocket, Data JPA), Flyway, virtual threads |
| Dados           | PostgreSQL 18, Redis 8 (opcional), Cloudflare R2 compatível com S3 (opcional)                     |
| Frontend        | Next.js 16 (App Router), React 19, TypeScript 6, CSS Modules, KaTeX                                |
| Mídia           | ffmpeg (MP4 H.264, capa JPEG, legendas .vtt e .srt), AWS SDK v2                                    |
| Observabilidade | Actuator, Micrometer, Prometheus, Blackbox Exporter, Grafana, logs em JSON                         |
| Testes          | JUnit 5, AssertJ, Testcontainers, Vitest, Playwright, k6                                           |
| Infra           | Docker, Docker Compose, GitHub Actions                                                             |

## 8. Como rodar

### Pré-requisitos

Docker, JDK 25 e Node.js 20.9 ou mais novo. Portas usadas: PostgreSQL **5432**, backend **8080** e frontend **3000**.

### Subindo

```bash
# 0. Configuração: copie o modelo e preencha pelo menos POSTGRES_DB, POSTGRES_USER e POSTGRES_PASSWORD
cp .env.example .env

# 1. PostgreSQL
docker compose up -d db

# 2. Backend (lê o .env da raiz e aplica as migrations)
cd backend && ./mvnw spring-boot:run          # Windows: .\mvnw.cmd spring-boot:run
curl localhost:8080/api/system/health         # {"status":"UP"}

# 3. Frontend, em outro terminal
cd frontend && npm install && npm run dev     # http://localhost:3000
```

Sem `RESEND_API_KEY`, o link de confirmação de e-mail aparece no log do backend. Sem R2, imagens ficam no banco e o
envio de vídeo fica desligado (ou use `STORAGE_LOCAL_DIR` com uma pasta do disco).

### Monitor (opcional)

`monitoring/docker-compose.yml` sobe Prometheus, Blackbox e Grafana já provisionados, com o painel e os alertas. Modelo
das variáveis em [`monitoring/.env.example`](monitoring/.env.example).

## 9. Testes

```bash
cd backend && ./mvnw verify                                       # unitários e integração (Testcontainers: precisa de Docker)
cd frontend && npm run lint && npm run typecheck && npm test && npm run build
cd frontend && npm run e2e                                        # navegador: sobe backend e frontend sozinho
```

| Tipo             | O quê                                                                                                                        |
| ---------------- | ---------------------------------------------------------------------------------------------------------------------------- |
| **Integração**   | API de verdade contra PostgreSQL, Redis e S3 em contêiner: cadastro, quests, respostas, feed, moderação, privacidade, menores |
| **Laboratório**  | Autor forjado ignorado, quem pode apagar e fixar, e-mail não confirmado só assiste, revert, continuar daqui, duas instâncias pelo Redis |
| **Migrations**   | O banco vazio sobe com todas as tabelas, e cada migration roda em ordem                                                     |
| **Vídeo**        | Conversão real com ffmpeg (pulada se o ffmpeg não estiver instalado)                                                         |
| **Frontend**     | Montagem da conversa, replay, feed, idade, fórmulas e dados estruturados (Vitest)                                            |
| **Navegador**    | Fluxos completos no Chrome, no computador e no celular (Pixel 7), incluindo acessibilidade com axe                         |

São 232 testes no backend (42 classes), 118 testes unitários no frontend e 121 cenários de navegador. O backend dos
testes de navegador sobe com banco descartável (`TestQuestiVersoApplication`), sem tocar em nenhum banco real.

## 10. CI

O workflow [`ci.yml`](.github/workflows/ci.yml) roda a cada push na `main` e em pull requests, em três jobs:

- **backend:** JDK 25, cache do Maven, ffmpeg e `./mvnw verify` com Testcontainers;
- **frontend:** `npm ci`, lint, tipos, testes unitários e build;
- **e2e:** depois dos dois, o Playwright sobe backend e frontend e roda os cenários no Chrome, no computador e no celular.

## 11. Variáveis de ambiente

Os valores vazios servem para o ambiente local. Modelo completo e comentado em [`.env.example`](.env.example).

| Variável                                  | Para que serve                                                                       |
| ----------------------------------------- | ------------------------------------------------------------------------------------ |
| `POSTGRES_HOST` / `PORT` / `DB` / `USER` / `PASSWORD` | Conexão com o banco                                                     |
| `SITE_URL`                                | Endereço público do site (links, sitemap, origem permitida do WebSocket)            |
| `PROXY_SECRET`                            | Segredo entre o Next e o backend para confiar no IP real                            |
| `SESSION_COOKIE_DOMAIN`                   | Domínio do cookie de sessão em produção (frontend e `api.` no mesmo domínio)        |
| `RESEND_API_KEY` / `MAIL_FROM`            | Envio de e-mails; vazio, o e-mail vai para o log                                    |
| `S3_ENDPOINT` / `S3_BUCKET` / `S3_ACCESS_KEY_ID` / `S3_SECRET_ACCESS_KEY` | Cloudflare R2 para imagens, vídeos e backup             |
| `REDIS_URL`                               | Laboratório e limites por IP entre várias instâncias                                |
| `METRICS_TOKEN`                           | Libera `/api/system/prometheus` para o monitor                                      |
| `REVIEW_ALL_MEDIA`                        | Valor inicial de "Revisar toda mídia antes de aparecer" (padrão `true`)            |
| `MINORS_ENABLED` / `MINORS_MINIMUM_AGE` / `AGE_VERIFICATION_PROVIDER` | Cadastro de menores com responsável (desligado)               |
| `DB_POOL_SIZE` / `VIDEO_WORKERS` / `VIDEO_THREADS` | Consumo do servidor                                                         |
| `LEGAL_CONTROLLER` / `PRIVACY_CONTACT_EMAIL` | Frontend: quem responde pelos dados nos Termos e na Política                     |

## 12. Estrutura do repositório

```
├── backend/
│   ├── src/main/java/com/questiverso/
│   │   ├── auth/ user/ profile/        ← contas, sessão, e-mail, perfil, seguir
│   │   ├── quest/ contribution/ link/  ← quests, respostas por nível, buracos de minhoca
│   │   ├── feed/ ritual/ notification/ ← feed, pergunta do dia, avisos
│   │   ├── lab/                        ← laboratório ao vivo: WebSocket, eventos, replay, Redis
│   │   ├── moderation/ block/ settings/← denúncias, bloqueios, interruptores do site
│   │   ├── media/ video/ storage/      ← imagens, vídeos, R2, backup
│   │   ├── guardian/ privacy/          ← menores e responsável, LGPD
│   │   └── config/ system/ seo/ scale/ ← segurança, saúde, métricas, sitemap
│   ├── src/main/resources/db/migration/ ← Flyway (V1 a V25)
│   └── Dockerfile                       ← imagem com ffmpeg
├── frontend/
│   ├── src/app/          ← páginas (feed, quest, lab, explorar, perfil, moderação, responsável...)
│   ├── src/components/   ← cartões, gaveta de respostas, chat do laboratório, formulários
│   ├── src/lib/          ← cliente da API, montagem da conversa, replay, vocabulário
│   └── e2e/              ← testes no navegador (Playwright)
├── monitoring/           ← Prometheus, Blackbox, Grafana (painel e alertas provisionados)
├── ops/backup/           ← backup diário do banco para o R2, com restauração
├── loadtest/             ← teste de carga com k6
├── docker-compose.yml    ← PostgreSQL e backend local
└── .github/              ← CI e imagens deste README
```

## 13. Limitações conhecidas

- **Ainda não está no ar.** Falta hospedagem, domínio e o domínio verificado no Resend.
- **Menores desligados.** O fluxo com responsável está pronto e testado, mas só liga depois da revisão jurídica e de
  um fornecedor real de verificação de idade.
- **Laboratórios do formato antigo.** Os primeiros laboratórios usavam um quadro com desenho (Yjs); eles ficam fora
  dos replays e não podem ser continuados.
- **Moderação humana.** Não há classificação automática de conteúdo: denúncias, revisão de mídia e alertas dependem
  de alguém olhando a fila.
- **Uma instância sem Redis.** Sem `REDIS_URL`, o laboratório e os limites por IP vivem na memória de um processo.

## 14. Histórico do projeto

| Fase                                   | Entregas                                                                                                  |
| -------------------------------------- | --------------------------------------------------------------------------------------------------------- |
| 1. Fundação                            | Monorepo, Spring Boot e Next.js, PostgreSQL com Flyway, Testcontainers                                    |
| 2 a 4. Quests e respostas              | Cadastro e login, quests, respostas por nível com fontes, "Me fez pensar"                                 |
| 5 a 8. Rede social                     | Feed vertical, edição, buracos de minhoca, perfil, seguir e feed "Seguindo"                               |
| 9 e 10. Laboratório e moderação        | Laboratório ao vivo com replay, denúncias, bloqueios, fila e histórico de moderação                       |
| 11. Novo visual                        | Linha do tempo, página da quest, compositor, perfil e imagens                                             |
| 12. Preparar a abertura                | LGPD, limites por IP, saúde do sistema, monitor no Grafana, e-mail e confirmação de conta                 |
| 13 e 14. Avisos e busca                | Notificações, busca sem acentos, faxina de textos apagados, equipe de moderação                           |
| 15 e 16. Laboratório 2.0 e rituais     | Agendamento, lembretes, replay no feed, pergunta do dia e resposta da semana                              |
| 17 e 18. Escala e vídeo                | Cloudflare R2, Redis entre instâncias, envio e conversão de vídeo                                         |
| 19 a 22. Privacidade e menores         | Perfil privado, responsável com verificação de idade, limites de tempo, proteções na moderação            |
| 20. Lançamento                         | Backup diário, checagem do perfil de produção, alertas, teste de carga                                    |
| Segurança antes da abertura            | Chat do laboratório conferido pelo servidor, interruptores do site, revisão de toda mídia, alerta na primeira denúncia |

---

<div align="center">

Feito por **Arthur Marques** ([@ArthurCoode](https://github.com/ArthurCoode)) como projeto de rede social com tempo
real, moderação e privacidade levadas a sério.

</div>
