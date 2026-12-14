# QuestiVerso — Plano do projeto

> **O universo das perguntas.**
> A rede social das mentes curiosas. Organizada em torno de grandes perguntas, não de posts.
> Recebe o curioso que nunca estudou física e intriga o físico que já sabe tudo.

**Autor:** Arthur Marques
**Versão:** 2.0 — dezembro de 2026 (antes chamado "Porquê")
**Status:** ideia e marca definidas, pré-MVP

---

## Sumário

1. [Visão](#1-visão)
2. [A marca](#2-a-marca)
3. [O vocabulário do app](#3-o-vocabulário-do-app)
4. [Por que agora](#4-por-que-agora)
5. [Para quem](#5-para-quem)
6. [O produto](#6-o-produto)
7. [Exemplos de quests](#7-exemplos-de-quests)
8. [Qualidade e segurança](#8-qualidade-e-segurança)
9. [Arquitetura](#9-arquitetura)
10. [Modelo de dados inicial](#10-modelo-de-dados-inicial)
11. [Roadmap](#11-roadmap)
12. [MVP em 10 semanas](#12-mvp-em-10-semanas)
13. [Como sair do zero](#13-como-sair-do-zero)
14. [Monetização](#14-monetização)
15. [Riscos](#15-riscos)
16. [Métricas](#16-métricas)
17. [Próximos 30 dias](#17-próximos-30-dias)
18. [O que você vai aprender construindo](#18-o-que-você-vai-aprender-construindo)
19. [Fontes](#19-fontes)

---

## 1. Visão

O QuestiVerso é uma rede social onde o conteúdo é o **pensamento**. Em vez de selfies e dancinhas, o feed mostra grandes perguntas, ideias, paradoxos, experimentos mentais e discussões entre pessoas curiosas.

Três princípios guiam tudo:

1. **A pergunta é o centro.** Cada grande pergunta é uma *quest* com página viva, que melhora com o tempo.
2. **Profundidade, não tempo de tela.** O algoritmo recompensa o que faz pensar, não o que prende.
3. **Feito por humanos.** O valor está no raciocínio de pessoas reais.

---

## 2. A marca

### 2.1 O nome

**QuestiVerso = questi + verso**

| Parte | Origem | Significado |
|---|---|---|
| **Questi** | Latim *quaestio*: "pergunta, investigação". Mesma raiz de "questão", "question" e "cuestión" | Perguntas |
| **Verso** | De "universo" e "multiverso" | Um mundo inteiro, sem fim |

O "i" de ligação segue a mesma regra de "multiverso" (multi + verso): é a forma latina de juntar palavras.

- **Pronúncia:** ques-ti-**VÉR**-so (força no "VÉR", como em "universo"). "Kes" ou "kwes" são ambos aceitos.
- **Escrita oficial:** `QuestiVerso`, com o V maiúsculo para mostrar as duas partes.
- **Slogan:** *QuestiVerso — o universo das perguntas.*
- **Apelido:** *Questi*.

### 2.2 Por que não "Porquê"

O nome anterior foi descartado após pesquisa:
- já existe um app de curiosidade chamado "por quê?" (porque.app), no mesmo assunto;
- existe marca "POR QUÊ?" em vigor no INPI na classe 41 (educação e entretenimento);
- porque.com e porque.com.br já estão registrados.

### 2.3 Disponibilidade (checada em 14/12/2026)

| Item | Situação |
|---|---|
| questiverso.com.br | Livre (R$ 40/ano no Registro.br) |
| questiverso.com | Livre |
| questiverso.app | Livre |
| Marca no INPI | Nenhum registro encontrado |
| Produtos com nome igual | Nenhum encontrado |
| @ no Instagram, TikTok e X | **A verificar** |

### 2.4 Proteção da marca

- [ ] Registrar questiverso.com.br, questiverso.com e questiverso.app.
- [ ] Criar `@questiverso` no Instagram, TikTok e X.
- [ ] Quando o produto tomar forma, pedir registro no INPI nas classes **9** (aplicativos), **42** (software e plataformas) e **45** (redes sociais).

> A busca no INPI não garante o registro: só o pedido formal garante.

### 2.5 Identidade visual

- Logo com as duas partes destacadas: `questi`**`verso`**.
- Visual escuro, como um quadro-negro à noite.
- Âmbar como cor principal; azul para o que está ao vivo e para os contrafactuais.
- Tipografia: Space Grotesk nos títulos, Inter no texto.

---

## 3. O vocabulário do app

Um nome só para fora; um vocabulário próprio para dentro. É o que as grandes redes fazem (Stories e Reels no Instagram, subreddits no Reddit).

| No app | Nome | Por quê |
|---|---|---|
| O app no dia a dia | **Questi** | O apelido curto, como "Insta" |
| Os usuários | **Questinautas** | Os exploradores do QuestiVerso |
| Uma pergunta publicada | **Quest** | "Postei uma quest"; em inglês, "quest" também é jornada |
| Os níveis de profundidade | **Superfície → Órbita → Mergulho → Abismo** | Uma viagem cada vez mais funda |
| A ligação entre perguntas | **Buraco de minhoca** | O atalho da física entre dois pontos do universo; aqui, entre duas quests |
| As salas ao vivo | **Laboratórios** | Onde as ideias são testadas em grupo |
| A curtida | **Me fez pensar** | Valoriza a reflexão, não a popularidade |
| Pergunta sem resposta | **Fronteira** | Onde termina o conhecimento humano |
| Resposta com outro ponto de vista | **Outro ângulo** | O "remix" do QuestiVerso |
| A quest do dia | **Quest do dia** | O "story" do QuestiVerso, que some em 24 horas |

**Exemplo de uso natural:** *"Caí num buraco de minhoca no Questi ontem: comecei numa quest sobre o zero e terminei no Abismo de física quântica."*

---

## 4. Por que agora

- **As grandes redes estão perdendo força.** O tempo diário em redes sociais vem caindo desde 2022, e parte grande dos usuários diz estar reduzindo o uso.
- **O motivo é o conteúdo de IA e o algoritmo de engajamento.** Os feeds viraram uma mistura de anúncios, conteúdo gerado por IA e trends rápidas.
- **Existe demanda pelo contrário.** Cerca de metade dos usuários de redes sociais quer passar mais tempo em plataformas alternativas, focadas em comunidade.
- **Não existe um lugar em português para curiosidade profunda.** Fóruns de ciência são técnicos e assíncronos; redes generalistas são rasas.

---

## 5. Para quem

| Perfil | O que busca | O que encontra no QuestiVerso |
|---|---|---|
| **Curioso** | Entender o universo sem precisar de formação | Quests fascinantes explicadas em níveis |
| **Estudante** | Ir além da sala de aula | Buracos de minhoca entre conceitos, debates, laboratórios |
| **Especialista** | Ser desafiado, não ensinar o básico | Contrafactuais, fronteiras, o nível Abismo |

O especialista é estratégico: dá credibilidade e atrai outros especialistas. Por isso existe uma camada inteira pensada para intrigar quem já sabe.

---

## 6. O produto

### 6.1 Tipos de quest

| Tipo | Para quem | Exemplo |
|---|---|---|
| **Como / por quê** | Curioso | "Como a matéria surge do nada?" |
| **Paradoxo** | Todos | "Como 0 pode ser nada, se nada não existe?" |
| **E se...?** | Todos | "E se a gravidade dobrasse amanhã?" |
| **Contrafactual histórico** | Especialista | "E se Einstein não tivesse existido?" |
| **O que quebraria** | Especialista | "Se a velocidade da luz fosse 100 km/h, o que deixaria de existir?" |
| **Defenda a teoria errada** | Especialista | "Monte o melhor argumento a favor do éter. Onde exatamente ele falha?" |
| **Fronteira** | Todos | "Por que existe mais matéria que antimatéria?" |

### 6.2 Página viva da quest

Cada quest tem uma página onde os questinautas contribuem com ângulos diferentes: física, matemática, filosofia, história, analogias, simulações e debates. As melhores contribuições sobem por "Me fez pensar" e pela reputação de quem reage.

### 6.3 Níveis de profundidade

| Nível | Público | Exigência |
|---|---|---|
| **Superfície** | Qualquer pessoa | Clareza, analogias |
| **Órbita** | Ensino médio e graduação | Conceitos corretos |
| **Mergulho** | Quem estuda a área | Fontes recomendadas |
| **Abismo** | Especialistas | Fontes obrigatórias; contrafactuais e fronteiras |

### 6.4 Buracos de minhoca

As quests são ligadas entre si num **grafo**. Exemplo de caminho:

```
Como a matéria surge do nada?
  └─> O que é o vácuo quântico?
        └─> O que é o "nada" na física?
              └─> Como 0 pode ser nada, se nada não existe?
                    └─> A matemática pode ser construída do zero?
```

Cada resposta abre novas quests. Cada questinauta percorre um caminho diferente.

### 6.5 Feed de curiosidades

Mostra quests novas, contribuições de quem você segue e quests das áreas que te interessam. O ranking privilegia profundidade e qualidade, não tempo de tela.

### 6.6 Laboratórios (salas ao vivo)

Salas onde várias pessoas pensam juntas num quadro colaborativo (texto, desenho, fórmulas, simulações):

| Tipo de laboratório | Para quê |
|---|---|
| **Explorar** | Puxar o fio de uma ideia em grupo |
| **Debater** | Duas visões sobre uma quest, com público |
| **Construir** | Montar uma simulação ou modelo juntos |
| **Resolver** | Problema e solução, para quem gosta |

### 6.7 Replay que vira post

Tudo o que acontece num laboratório é gravado como uma sequência de eventos. O replay **não é um vídeo**: é a reexecução desses eventos na tela de quem assiste. Isso permite:

- custo de armazenamento muito menor que vídeo;
- nitidez perfeita em qualquer tela;
- **interatividade:** pausar, copiar uma fórmula, ver o comentário de um passo, ou tocar em "continuar daqui" e abrir um novo laboratório a partir daquele ponto.

### 6.8 Selos honestos

| Selo | Significado |
|---|---|
| **Consenso científico** | A comunidade científica concorda |
| **Especulação** | Hipótese plausível, sem confirmação |
| **Fronteira** | Ninguém sabe ainda |
| **Sem fonte** | Marcado pela comunidade como sem base |

### 6.9 Do Instagram para o QuestiVerso

| Instagram | No QuestiVerso |
|---|---|
| Post | Quest |
| Feed | Quests e contribuições de quem você segue |
| Reels | Replays interativos dos laboratórios |
| Stories | Quest do dia, que some em 24 horas |
| Live | Laboratório de debate ou exploração com público |
| Perfil em grade | Quests e contribuições do questinauta |
| Explorar | Por área: universo, matéria, tempo, mente, matemática, história da ciência |
| Remix | Outro ângulo |
| Curtida | Me fez pensar |

---

## 7. Exemplos de quests

Estes exemplos definem o tom do produto.

### "Como a matéria se forma a partir do nada?"

**Superfície:** na física, o "nada" não é vazio. Mesmo um espaço sem nenhum átomo está cheio de campos invisíveis que vibram o tempo todo. A matéria é como uma onda que se levanta num oceano calmo: o oceano já estava ali.

**Órbita:** pela equação E = mc², energia pode virar matéria. Com energia concentrada o suficiente, surgem pares de partícula e antipartícula. Os aceleradores de partículas fazem isso todos os dias.

**Mergulho:** se energia gera matéria e antimatéria em quantidades iguais, e elas se aniquilam ao se encontrar, por que sobrou matéria suficiente para existir um universo? **Fronteira.**

### "Como 0 pode ser nada, se nada não existe?"

**Superfície:** o zero não é o nada. É um nome que damos para a ausência, como um mapa de uma sala vazia: o mapa existe, mesmo que a sala esteja vazia.

**Órbita:** por isso o zero demorou para ser aceito como número. Matemáticos indianos, como Brahmagupta, no século 7, passaram a fazer contas com ele.

**Mergulho:** a matemática moderna constrói todos os números a partir do nada. O conjunto vazio { } é o 0. O 1 é o conjunto que contém o vazio. O 2 contém o 0 e o 1. E assim até o infinito.

### "E se Einstein não tivesse descoberto a relatividade?" (Abismo)

- **A restrita provavelmente sairia em poucos anos:** Lorentz e Poincaré já tinham boa parte da matemática em 1905. Faltava o salto de interpretação.
- **A geral é outra história:** Hilbert chegou às equações de campo quase junto com Einstein, em 1915, mas o caminho conceitual (princípio da equivalência, gravidade como curvatura) era de Einstein. Muitos físicos acham que poderia ter demorado décadas sem ele.
- **O que mudaria:** sem relatividade geral, não haveria GPS preciso. Os relógios dos satélites andam em outro ritmo, e sem correção o erro de posição cresceria quilômetros por dia. A cosmologia do Big Bang também nasce dessas equações.
- **A pergunta que fica:** que descobertas dependem de uma única pessoa, e quais aconteceriam de qualquer jeito?

---

## 8. Qualidade e segurança

### 8.1 Contra pseudociência

Temas como "quântico" atraem charlatanismo. Defesas:

- nos níveis Mergulho e Abismo, contribuição sem fonte não sobe;
- a comunidade pode aplicar o selo "Sem fonte";
- especialistas verificados têm peso maior nos níveis profundos.

### 8.2 Feito por humanos

- Conteúdo gerado por IA precisa ser sinalizado.
- O ranking prioriza o que foi pensado por pessoas.

### 8.3 Segurança de menores

O público mistura adultos e adolescentes. Regras obrigatórias desde a primeira versão:

- perfil de menor **privado por padrão**;
- **sem mensagem direta** entre adultos e menores;
- laboratórios com menores sempre moderados;
- consentimento dos responsáveis e LGPD para menores;
- denúncia e bloqueio disponíveis desde o dia 1;
- uploads de imagem passam por moderação.

---

## 9. Arquitetura

### 9.1 Visão geral

```
                ┌──────────────────────────────┐
                │   Front (Next.js + KaTeX)    │
                └──────┬───────────────┬───────┘
                       │ REST          │ WebSocket
          ┌────────────▼─────┐   ┌─────▼──────────────────┐
          │  Core API        │   │  Laboratórios ao vivo   │
          │  Java / Spring   │   │  Yjs (CRDT) + sync      │
          └──┬───────┬───────┘   └─────┬──────────────────┘
             │       │                 │ eventos
   ┌─────────▼┐  ┌───▼──────┐   ┌──────▼──────────┐
   │PostgreSQL│  │  Redis   │   │ Log de eventos  │──> Replay / Posts
   │ + grafo  │  │feed/cache│   └─────────────────┘
   └──────────┘  └──────────┘
             │
   ┌─────────▼──────────┐   ┌─────────────────────┐
   │ Busca textual      │   │ Moderação (central) │
   └────────────────────┘   └─────────────────────┘
```

### 9.2 Camadas

| Camada | Tecnologia | Por quê |
|---|---|---|
| Front | Next.js + KaTeX + canvas | Páginas ricas, fórmulas renderizadas na hora, quadro livre |
| Core / API | Java + Spring Boot | Quests, contribuições, perfis, reputação |
| Grafo (buracos de minhoca) | PostgreSQL no início; banco de grafos quando a escala pedir | Começar simples e migrar só quando necessário |
| Laboratórios | Yjs (CRDT) + servidor de sincronização + WebSocket | Várias pessoas editando o mesmo quadro sem conflito |
| Replay e posts | Log de eventos por laboratório (event sourcing) | Replay = reexecução dos eventos; barato e interativo |
| Feed | Fan-out híbrido + ranking por valor | O problema clássico do Instagram, com ranking por profundidade |
| Cache e contadores | Redis | "Me fez pensar" e seguidores em escala sem travar o banco |
| Busca | Busca textual com sinônimos | Encontrar quests escritas de jeitos diferentes |
| Simulações | Sandbox isolada | Código enviado por usuários precisa rodar isolado |
| Moderação | Serviço central e auditável | Regras de menores, denúncias, selos |

### 9.3 Decisões importantes

**Feed: fan-out na escrita ou na leitura?**
- *Na escrita:* quando alguém publica, a quest é copiada para o feed de cada seguidor. Leitura rápida, mas caro para quem tem muitos seguidores.
- *Na leitura:* o feed é montado quando a pessoa abre o app. Escrita barata, leitura mais lenta.
- *Híbrido (alvo):* fan-out na escrita para a maioria e na leitura para contas com muitos seguidores. No MVP, começar com o feed cronológico montado na leitura.

**Grafo: PostgreSQL ou banco de grafos?**
- No começo, uma tabela de ligações (`quest_link`) com consultas recursivas resolve.
- Migrar para um banco de grafos só quando a navegação profunda e a recomendação ficarem lentas.

**Replay: vídeo ou eventos?**
- Eventos. Cada edição do laboratório já existe como evento no CRDT; gravar e reexecutar é mais barato, mais nítido e permite interação.

---

## 10. Modelo de dados inicial

```
user (questinauta)
  id, username, display_name, bio, birth_date, is_minor,
  is_verified_expert, expertise_area, created_at

quest
  id, title, type (how_why | paradox | what_if | counterfactual |
  what_breaks | steelman | frontier), status_badge, author_id, created_at

contribution
  id, quest_id, author_id, depth_level (surface | orbit |
  deep_dive | abyss), angle (physics | math | philosophy | history |
  analogy | simulation), body, has_sources, score, created_at

source
  id, contribution_id, url, title

quest_link  (buraco de minhoca)
  from_quest_id, to_quest_id, relation (leads_to | related |
  prerequisite), created_by

reaction  (me fez pensar)
  user_id, contribution_id, created_at

follow
  follower_id, followed_id, created_at

lab  (laboratório)
  id, quest_id, type (explore | debate | build | solve),
  host_id, has_minors, status, created_at

lab_event
  lab_id, seq, author_id, payload (CRDT update), created_at

post
  id, author_id, kind (quest | contribution | replay),
  ref_id, created_at

report
  id, reporter_id, target_type, target_id, reason, status
```

Notas:
- `lab_event.seq` garante a ordem do replay.
- `is_minor` é a base das regras de segurança; nunca é inferido, vem do cadastro.
- `has_sources` alimenta a regra de que contribuições profundas sem fonte não sobem.
- O código usa nomes em inglês; a interface usa o vocabulário do QuestiVerso.

---

## 11. Roadmap

| Fase | Período | Entregas |
|---|---|---|
| **1. MVP** | Semanas 1–10 | Páginas de quest, níveis, buracos de minhoca, perfil, feed cronológico, laboratório simples com replay, moderação |
| **2. Comunidade** | Meses 3–6 | Quest do dia, outro ângulo, reputação, notificações, debates com público |
| **3. Profundidade** | Meses 6–12 | Especialistas verificados, simulações interativas, ranking por valor, replay interativo completo |
| **4. Escala** | Ano 2+ | Feed híbrido, banco de grafos, recomendação, app mobile, versão internacional (Questiverse) |

---

## 12. MVP em 10 semanas

| Semanas | Entrega | O que você aprende |
|---|---|---|
| 1–2 | Página de quest com contribuições e "Me fez pensar" | Modelagem, API REST em Spring |
| 3–4 | Níveis de profundidade e buracos de minhoca | Consultas recursivas, primeiro grafo |
| 5–6 | Perfil, seguir, feed cronológico | Feed, paginação por cursor |
| 7–8 | Laboratório simples com replay | CRDT, WebSocket, event sourcing |
| 9–10 | Moderação, regras de menores, selos; lançamento fechado para 50 questinautas | Segurança, LGPD, autorização |

**Fica para depois:** ranking inteligente, simulações, especialistas verificados, lives.

---

## 13. Como sair do zero

1. **Escrever as primeiras 100 quests**, cada uma com pelo menos dois níveis. Ninguém entra numa rede vazia, e isso define o tom.
2. **As quests são o marketing.** Vídeos curtos no Instagram e TikTok com a pergunta como gancho, terminando com "a discussão continua no QuestiVerso".
3. **Convidar especialistas a mão:** professores da faculdade, divulgadores científicos, alunos de física e matemática. Pergunta-chave: *"qual contrafactual da sua área você adoraria discutir?"*
4. **Lançamento fechado** para 50 questinautas antes de abrir.

---

## 14. Monetização

Somente depois de ter comunidade ativa.

- **Grátis para todos**, sem anúncio que dependa de prender a atenção.
- **Premium:** trilhas profundas, laboratórios com especialistas, acesso antecipado a debates.
- **Escolas e universidades:** turmas usando as quests como material.
- **Patrocínio** de instituições científicas e empresas de tecnologia em séries de quests.

---

## 15. Riscos

| Risco | Mitigação |
|---|---|
| Começo vazio | 100 quests iniciais, convites a mão, lançamento fechado |
| Pseudociência e baixa qualidade | Níveis com exigência de fonte, selos, peso de especialistas |
| Segurança de menores | Regras desde a primeira versão, moderação central |
| Virar "mais um fórum" | Proteger os três diferenciais: níveis, buracos de minhoca e replay |
| Perder o nome | Registrar domínios e @ agora; pedir marca no INPI quando o produto tomar forma |
| Tempo limitado (trabalho + faculdade) | MVP pensado para ~15 horas por semana, fases curtas |
| Perder o interesse após o MVP | Questinautas reais e calendário de lançamento como compromisso externo |

---

## 16. Métricas

| Métrica | Por que importa |
|---|---|
| **Retorno em 7 dias** | O principal sinal: a pessoa volta sozinha |
| Profundidade média | Quantos níveis os questinautas descem por quest |
| Buracos de minhoca por sessão | Se a navegação entre quests funciona |
| Contribuições por questinauta ativo | Se as pessoas participam ou só leem |
| Especialistas ativos no Abismo | Se a camada para quem já sabe funciona |

**O sinal de que deu certo:** alguém desce até o Abismo e volta no dia seguinte para continuar a discussão.

---

## 17. Próximos 30 dias

- [ ] **Hoje:** registrar questiverso.com.br, questiverso.com e questiverso.app; criar `@questiverso` nas redes.
- [ ] **Semana 1:** escrever as primeiras 20 quests, com dois níveis cada. É o produto antes do código.
- [ ] **Semana 2:** modelo de dados (quest, contribuição, nível, buraco de minhoca) e API em Spring Boot.
- [ ] **Semana 3:** página de quest em Next.js, com níveis e "Me fez pensar".
- [ ] **Semana 4:** mostrar para 10 pessoas curiosas e 2 especialistas; observar quais quests abrem, até onde descem e o que comentam.

---

## 18. O que você vai aprender construindo

| Conceito | Onde aparece |
|---|---|
| Modelagem de dados e APIs REST | Quests, contribuições, reações |
| Grafos e consultas recursivas | Buracos de minhoca |
| Feed e fan-out | O feed estilo Instagram |
| CRDT e sincronização em tempo real | Laboratórios |
| Event sourcing | Replay e posts interativos |
| Cache e contadores distribuídos | Reações e seguidores em escala |
| Busca textual | Encontrar quests |
| Sandbox e isolamento | Simulações enviadas por usuários |
| Segurança, autorização e LGPD | Regras de menores e moderação |
| Ranking e recomendação | Feed por valor |

Esses são exatamente os temas cobrados em entrevistas de empresas grandes de tecnologia.

---

## 19. Fontes

Contexto de mercado:

- Queda do tempo em redes sociais (pesquisa GWI): https://www.domusweb.it/en/news/2026/02/03/end-of-social-media-decline-in-activity.html
- Americanos reduzindo o uso de redes (American Psychiatric Association): https://san.com/cc/in-2025-americans-detoxed-from-social-media-in-2026-theyre-quitting-altogether/
- Cansaço com IA e algoritmos, demanda por plataformas de comunidade (Sprout Social): https://euronews.com/next/2026/01/08/ai-overwhelm-and-algorithmic-burnout-how-2026-will-redefine-social-media

Checagem do nome:

- Registro.br: https://registro.br/busca-dominio/?fqdn=questiverso.com.br
- ICANN Lookup: https://lookup.icann.org/en
- INPI, consulta de marcas: https://busca.inpi.gov.br/pePI/
- App "por quê?" (motivo da troca de nome): https://porque.app




Atualizações: 

**Banco:** PostgreSQL 18. Credenciais no `.env` (modelo em `.env.example`); detalhes em [db.md](db.md).
