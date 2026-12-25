# Banco de dados do QuestiVerso

**Banco:** PostgreSQL 18
**Migrações:** Flyway (`backend/src/main/resources/db/migration/`)
**Tabelas:** 20 (18 do produto e 2 de sessão)
**Acessos:** no arquivo `.env` da raiz, que não vai para o Git (modelo em `.env.example`)


---

## Convenções

| Convenção | Regra | Por quê |
|---|---|---|
| IDs | `UUID` com `uuidv7()` | Não revela quantidade de registros e já vem ordenado pelo tempo |
| Datas | Sempre `TIMESTAMPTZ` | Guarda o fuso horário |
| Listas de valores | `VARCHAR` + `CHECK` (não `ENUM`) | Mais fácil de alterar em migrações futuras |
| Nomes | Tabelas e colunas em inglês, no plural (`users`, `quests`) | Padrão do código Java |
| Exclusão de conteúdo | Lógica, nunca `DELETE`: `deleted_at` quando o autor apaga, `hidden_at` quando a moderação esconde | Moderação pode desfazer e manter evidência, e sabe quem tirou do ar |
| Edição de conteúdo | `edited_at`, preenchido pela aplicação só quando o autor muda o conteúdo | Mostra "editado" sem confundir com reações ou moderação |
| Unicidade de texto | Índice único com `lower(...)` | "Arthur" e "arthur" contam como iguais |
| Dados que mudam com o tempo | Não são guardados (ex.: idade é calculada de `birth_date`) | Evita dados desatualizados |
| `updated_at` | Atualizado por trigger (`set_updated_at`). Em `contributions`, só quando o conteúdo muda | Funciona mesmo em alterações feitas fora do Java |

---

## Tabelas

### Usuários e relações
| Tabela | O que guarda |
|---|---|
| `users` | Questinautas: login, perfil, papel (`user`, `moderator`, `admin`), suspensão e perfil privado (`private_profile`, V20) |
| `follows` | Quem segue quem |
| `follow_requests` | Pedidos para seguir um perfil privado, esperando resposta (V20) |
| `user_blocks` | Quem bloqueou quem |
| `guardian_consents` | Convites enviados aos responsáveis de menores, com link de uso único que vence (`expires_at`, V20) e a conta de quem respondeu (`guardian_id`, V21) |
| `guardian_links` | O vínculo ativo entre um adolescente e o responsável, com os limites: minutos por dia, horário de descanso, quem aprova seguidores e pausa (V21) |
| `consent_events` | Histórico do consentimento: convite, autorização, recusa, pausas, mudanças de limite, maioridade e exclusão (V21) |
| `age_checks` | Verificações de idade de quem vai ser responsável: fornecedor, referência, estado e só o resultado (V21) |
| `usage_days` | Minutos de uso por dia de cada adolescente, apagados depois de 90 dias (V21) |

### Conteúdo
| Tabela | O que guarda |
|---|---|
| `quests` | As perguntas, com tipo e selo |
| `areas` | Áreas fixas do Explorar (Universo, Matéria, Tempo, Mente, Matemática, História da ciência) |
| `quest_areas` | Ligação muitos-para-muitos entre quests e áreas |
| `contributions` | Respostas a uma quest, por nível de profundidade e ângulo |
| `sources` | Links de fonte de cada contribuição |
| `reactions` | "Me fez pensar" em contribuições |
| `quest_links` | Buracos de minhoca: ligações entre quests (o grafo) |
| `daily_quests` | Reservada desde a V1 e sem uso: a Pergunta do dia mora em `daily_questions` |
| `daily_questions` | A Pergunta do dia, escolhida pela moderação ou sorteada (V17) |
| `weekly_answers` | A resposta mais pensada de cada semana (V17) |
| `videos` | Vídeos das quests: estado da conversão, chaves no armazenamento, duração, tamanho e legenda (V19) |

### Laboratórios
| Tabela | O que guarda |
|---|---|
| `labs` | Salas ao vivo, com tipo, status, moderador e `hidden_at` |
| `lab_participants` | Quem participou, com qual papel e se foi removido (`removed_at`) |
| `lab_events` | Eventos binários do Yjs, base do replay |
| `lab_reminders` | Quem pediu para ser avisado quando um laboratório agendado começar (V16) |

### Moderação e sistema
| Tabela | O que guarda |
|---|---|
| `reports` | Denúncias de usuários |
| `moderation_actions` | Histórico de auditoria de toda ação de moderação |
| `notifications` | Notificações de cada usuário |
| `media` | Imagens enviadas (imagem de quest e foto de perfil), já regravadas em JPEG. Os bytes ficam no banco (V9) ou no R2, em `storage_key` (V18). `review_status` e `original_sha256` (V22) |
| `blocked_files` | Impressões digitais SHA-256 de arquivos que a moderação bloqueou, recusados em qualquer envio (V22) |
| `media_trash` | Arquivos de imagens e vídeos apagados, esperando a limpeza no R2 (V18) |
| `spring_session` | Sessões de login. Estrutura definida pelo Spring Session, fora das convenções acima |
| `spring_session_attributes` | Dados de cada sessão (quem está logado, token CSRF) |

---

## Regras principais

### Garantidas pelo banco
- **Usernames e e-mails únicos**, sem diferenciar maiúsculas e minúsculas.
- **Ninguém segue ou bloqueia a si mesmo** (`CHECK` em `follows` e `user_blocks`).
- **Uma reação por pessoa por contribuição** (chave primária composta em `reactions`).
- **Um follow por par de usuários** (chave primária composta em `follows`).
- **Uma ligação por par de quests**, e nenhuma quest ligada a ela mesma (`quest_links`).
- **Uma quest do dia por dia** (data como chave primária em `daily_quests`).
- **Laboratório que aceita menores precisa ter moderador** (`CHECK` em `labs`).
- **Laboratório não pode terminar antes de começar** (`CHECK` em `labs`).
- **Fontes só aceitam links `http://` ou `https://`**, bloqueando `javascript:` e similares.
- **Tipos, níveis, ângulos e status só aceitam valores da lista** (`CHECK` em cada coluna).
- **Eventos de laboratório têm ordem única** (chave `(lab_id, seq)` em `lab_events`).
- **Uma denúncia aberta por pessoa para o mesmo alvo** (índice único parcial `ux_reports_open_once`, V8).
- **Toda ação de moderação tem moderador**, menos o esconder automático (`CHECK` em `moderation_actions`, V8).

### Garantidas pela aplicação (Java)
- **Contribuições nos níveis Mergulho e Abismo precisam de fonte.** Cada contribuição aceita até 10.
- **Ninguém reage à própria contribuição.**
- **Contribuição ou quest escondida** não aparece e não recebe respostas nem reações.
- **Alvo de denúncia e de moderação precisa existir** (relação polimórfica, sem chave estrangeira).
- **Cadastro só para maiores de 18 anos**, até existirem consentimento dos responsáveis e perfil privado.
- **Conta suspensa** (`suspended_until` no futuro) não entra e perde a sessão aberta no pedido seguinte.
- **Quest:** título de 10 a 200 caracteres, contexto de até 5.000 e de 1 a 3 áreas.
- **Selo da quest** (`status_badge`) não é escolhido por quem cria.
- **Quest escondida ou apagada** (`hidden_at` ou `deleted_at` preenchido) some da lista e responde 404. Suas respostas somem junto.
- **Só o autor edita ou apaga** a própria quest ou resposta. O nível de uma resposta nunca muda depois de publicada.
- **Editar uma resposta troca as fontes**: as antigas são removidas e as novas, gravadas.
- **Buracos de minhoca:** qualquer pessoa logada liga duas quests visíveis. Um par só se liga uma vez, em qualquer sentido (se existe A → B, B → A é recusado).
- **Remover um buraco de minhoca** cabe a quem criou a ligação ou a quem criou a quest de origem. A remoção apaga a linha de verdade, como uma reação, porque `created_by` já guarda a autoria e abusos ficam com a moderação.
- **Ligações com quest escondida ou apagada** somem das listas e do mapa, sem apagar a linha.
- **Perfis são públicos** nesta fase: só há cadastro de maiores de 18. Perfil privado e pedido de seguir ficam para as regras de menores.
- **Ninguém segue a si mesmo** (`CHECK` em `follows`) e seguir de novo não dá erro (`ON CONFLICT DO NOTHING`). Deixar de seguir apaga a linha.
- **Feed "Seguindo"** junta as quests criadas e as respondidas por quem a pessoa segue, pela atividade mais recente de cada quest, ignorando conteúdo escondido ou apagado.
- **Nome de exibição e bio** são editáveis; o username não muda.
- **Laboratório nasce ao vivo** (`status = 'live'`, `started_at` preenchido). O status `scheduled` fica reservado para o agendamento.
- **Uma pessoa tem no máximo um laboratório ao vivo** (índice único parcial `ux_labs_live_host`). Só quem abriu encerra.
- **Laboratório sem nenhum evento por 60 minutos** é encerrado sozinho (tarefa agendada a cada minuto).
- **Quem escreve na conversa:** pessoas logadas com e-mail confirmado (e, se adolescentes, liberadas pelo responsável), até 20 por sala. Visitantes, quem não confirmou o e-mail e quem passar do limite só assistem. Até 200 conexões por sala.
- **`lab_events.payload` guarda eventos em JSON, conferidos pelo servidor** (desde 25/12/2026). O navegador manda pedidos (`say`, `delete`, `think`, `pin`); o servidor confere e grava o evento com o autor tirado da sessão, nunca do navegador: `say` (`id` gerado pelo servidor, `by`, `text` de até 1000 caracteres, `reply`), `delete` (a própria mensagem, ou qualquer uma para quem abriu e a moderação), `think` (`on`, nunca na própria mensagem), `pin` (só quem abriu e a moderação), `revert` (`to`, o ponto escolhido) e `seed` (o estado copiado por "Continuar daqui"). A coluna `labs.format` (V24) separa `chat` de `board`, os laboratórios do quadro antigo, que ficam fora dos replays e não podem ser continuados (409).
- **Limites por laboratório:** 8 KB por pedido, 20.000 eventos e 16 MB no total; até 5 pedidos por segundo por conexão, com folga de 20 (acima disso a conexão cai).
- **"Continuar daqui"** cria um laboratório novo da mesma quest com `forked_from_lab_id` e `forked_at_seq`. O servidor monta a conversa naquele ponto e grava como evento 1 (`seed`) da sala nova (até 2 MB).
- **Laboratório de quest escondida ou apagada** some: a API responde 404 e a conexão ao vivo é recusada.
- **Presença e "digitando…"** não são gravados: só passam pela conexão (o "digitando" usa a mensagem de cursor).
- **Bloquear** desfaz o seguir nos dois sentidos e esconde tudo nos dois sentidos: quests, respostas, feeds, perfil (quem foi bloqueado recebe 404), listas de seguidores, ligações e laboratórios. Quem foi bloqueado não segue, não responde as quests de quem bloqueou e não entra nos laboratórios dessa pessoa. Ninguém é avisado.
- **Denúncia:** de pessoa, quest, resposta ou laboratório visível; ninguém denuncia a si mesmo nem o próprio conteúdo; até 20 por pessoa a cada 24 horas.
- **Esconder automático:** com denúncias abertas de 3 pessoas diferentes, a quest, a resposta ou o laboratório sai do ar até a revisão (`auto_hide`, sem moderador).
- **Moderação** (`role` `moderator` ou `admin`): esconde e restaura conteúdo, suspende por 1, 7 ou 30 dias ou para sempre (`suspended_until` em 9999-12-31), reativa, avisa, encerra laboratório e descarta denúncias. Esconder, suspender e avisar resolvem as denúncias do alvo; restaurar e descartar as descartam. Ninguém modera a si mesmo; só `admin` modera outra pessoa da moderação; ninguém modera `admin`.
- **Quem teve conteúdo escondido, foi suspenso ou avisado** ganha uma notificação `moderation`. A quest escondida responde 410 só para quem a escreveu.
- **Suspender** também tira a pessoa dos laboratórios abertos na hora.
- **Laboratório escondido** (`labs.hidden_at`) some de todas as listas e termina se estava ao vivo.
- **Expulsar do laboratório** (quem abriu ou a moderação) marca `lab_participants.removed_at`: a pessoa sai na hora, não volta e some da lista de quem participou.
- **Voltar a conversa** (quem abriu ou a moderação) grava um evento `revert` com o ponto escolhido: a conversa volta a ser o que era naquele ponto. O replay continua mostrando tudo.
- **Interruptores do site** (`site_setting_changes`, V25): cada mudança da administração vira uma linha com `key` (`labs`, `registration`, `videos`, `review_media`), `enabled`, quem mudou e quando; o valor atual é a linha mais recente, e sem nenhuma linha vale o padrão do `application.properties`.
- **Login:** 5 senhas erradas para o mesmo e-mail em 15 minutos bloqueiam novas tentativas até a mais antiga sair da janela (429). Fica na memória do backend.
- **Trocar a senha** pede a atual e apaga as outras sessões da pessoa em `spring_session`. "Sair dos outros aparelhos" faz o mesmo sem trocar a senha.
- **Regras de menores:** perfil privado por padrão e sem mensagem direta com adultos.
- **Contador `think_count`** é atualizado na mesma transação que cria a reação.
- **Imagens (V9):** só JPEG ou PNG de até 5 MB; o servidor regrava em JPEG (lado maior de 1600 px na quest, 512 × 512 na foto), o que apaga metadados como o GPS. No máximo 30 envios por pessoa por dia (429). Só a dona usa a imagem, e só para o fim com que ela foi enviada (`purpose`). Antes de ser usada, só a dona vê; depois, a imagem de uma quest visível e qualquer foto de perfil são públicas. Uma tarefa a cada 6 horas apaga imagens com mais de 1 dia que nenhuma quest ou pessoa usa.
- **Descrição da imagem (V11):** `quests.image_alt` guarda o texto alternativo que a autora escreve, com até 300 caracteres e sem caracteres de controle. Vazio vira `NULL`, e tirar a imagem apaga a descrição. Leitores de tela e buscadores usam esse texto.
- **Cache das imagens:** uma imagem pública responde com `Cache-Control: public, max-age=86400, stale-while-revalidate=604800` e `ETag` igual ao id. Como o id muda quando a imagem muda, o navegador pode reaproveitar a cópia e só pergunta de novo com `If-None-Match`, recebendo `304` sem os bytes. Imagens ainda sem uso continuam `no-store`.
- **Mapa do site:** `GET /api/sitemap` é público e lista só o que um visitante consegue abrir: quests visíveis de autoras não suspensas (com a data da última mudança, contando edição e resposta nova) e pessoas não suspensas que publicaram algo visível. Limite de 45 mil de cada, cache de 1 hora. O frontend transforma isso no `/sitemap.xml`.
- **Termos aceitos (V12):** `users.terms_version` e `users.terms_accepted_at` guardam a versão dos Termos e da Política aceita no cadastro (campo `acceptedTerms`, obrigatório) ou depois, em `PUT /api/me/terms`. Os dois são preenchidos juntos ou ficam os dois vazios. `GET /api/me` traz `termsAccepted`, falso quando a versão guardada não é a atual (`Terms.CURRENT_VERSION`).
- **Excluir conta (V12):** `DELETE /api/me` com a senha. A linha de `users` fica (denúncias e histórico da moderação apontam para ela), mas recebe `deleted_at` e tem username, e-mail, nome, bio, data de nascimento (1900-01-01) e senha trocados. Na mesma transação: quests e respostas ganham `deleted_at`, imagens e foto são apagadas de `media`, reações saem e descontam o `think_count`, seguir, bloqueios, participações em laboratório e notificações são apagados, `lab_events.author_id` vira `NULL` e os laboratórios que a pessoa abriu são ocultados. Todas as sessões são encerradas. `findByEmail` e `findByUsername` ignoram contas excluídas, então o e-mail e o username ficam livres.
- **Baixar meus dados:** `GET /api/me/export` devolve um JSON (anexo, `no-store`) com conta, quests, respostas, reações, seguir, bloqueios, buracos de minhoca, laboratórios, imagens, denúncias feitas e notificações, inclusive o que foi apagado. Até 5 por hora.
- **Limites por IP:** cadastro, até 5 contas por hora por IP (só contam cadastros que deram certo); login, até 30 erros de senha em 15 minutos por IP, somados entre e-mails diferentes, além dos 5 por e-mail. O IP vem do cabeçalho `X-QV-Client-IP` só quando o pedido traz também `X-QV-Proxy-Secret` igual a `PROXY_SECRET`; sem isso vale o IP da conexão. Os contadores ficam na memória.
- **Confirmação de e-mail (V13):** `users.email_verified_at` (contas anteriores à V13 contam como confirmadas). O cadastro envia um link `/confirmar-email?codigo=` que vale 24 horas; `POST /api/auth/email/verify` confirma e `POST /api/me/email/verification` reenvia (3 por hora). Sem confirmar, a pessoa lê, segue, denuncia, bloqueia e mexe na própria conta, mas qualquer outra escrita responde 403 "Confirme seu e-mail para publicar" (`auth/EmailConfirmationGate`, desligável por `questiverso.email.verification-required`). `GET /api/me` traz `emailVerified`.
- **Troca de senha por e-mail (V13):** `POST /api/auth/password/forgot` responde 204 sempre (não revela se o e-mail existe), envia no máximo 3 links por hora para o mesmo e-mail e aceita 10 pedidos por hora por IP. O link `/nova-senha?codigo=` vale 1 hora; `POST /api/auth/password/reset` troca a senha, confirma o e-mail, encerra todas as sessões e manda o aviso "senha trocada" (também enviado ao trocar a senha em Configurações). `email_tokens` guarda só o SHA-256 do código, cada link vale uma vez, pedir outro cancela o anterior e registros com mais de 7 dias são apagados.
- **Notificações (V14):** tipos `new_contribution` (resposta na sua quest), `reaction` ("me fez pensar" na sua resposta), `new_follower`, `new_link` (buraco de minhoca ligado à sua quest) e `moderation` (com `detail`: `hide_content`, `auto_hide`, `suspend_user`, `warn_user`, `remove_image`). Respostas e reações não lidas no mesmo alvo se juntam (`actor_count`, índice `ux_notifications_grouped`). Ninguém é avisado das próprias ações nem por quem bloqueou ou foi bloqueado; seguir de novo não repete o aviso. A lista esconde avisos de quests ou respostas apagadas ou ocultadas e de contas excluídas. `users.muted_notifications` guarda os tipos desligados (moderação não desliga). Avisos com mais de 90 dias são apagados. Rotas: `GET /api/me/notifications?cursor=`, `GET /api/me/notifications/unread`, `POST /api/me/notifications/read` (`{"ids":[...]}` ou `{}` para todas), `GET`/`PUT /api/me/notifications/settings`.
- **Busca sem acentos (V15):** função `qv_fold` (`lower` + `unaccent`, IMMUTABLE) e índices trigram sobre ela em `users.username`, `users.display_name` e `quests.title`. O Java dobra o termo do mesmo jeito (`config/SearchText`).
- **Faxina (V15):** todo dia às 4h30 (horário de Brasília) `privacy/ContentPurge` troca o texto de quests e respostas apagadas há mais de 30 dias por "Quest apagada"/"Resposta apagada", apaga contexto, imagens e fontes e marca `purged_at`; também apaga as edições de laboratórios abertos por contas excluídas há mais de 30 dias. Conteúdo só ocultado pela moderação não entra na faxina.
- **Moderação (V15):** a fila mostra a imagem da quest ou a foto do perfil denunciado; a ação `remove_image` tira só a imagem (apaga de `media`) e avisa a pessoa. A administração vê a aba Equipe: `GET /api/mod/team` e `PUT /api/mod/team/{username}` com `{"role":"moderator"|"user"}`, registrados como `change_role`. Ninguém muda o próprio papel, e o papel `admin` só muda direto no banco.
- **Bloqueio no laboratório:** bloquear tira na hora a outra pessoa da sala ao vivo que você abriu, e você da sala ao vivo que ela abriu.
- **Menores, vínculo (V21):** `qv_is_minor(birth_date)` calcula a idade no horário de Brasília. Uma conta de menor sem vínculo ativo em `guardian_links` não publica (`auth/EmailConfirmationGate` com `guardian/MinorAccess`); com vínculo pausado (`suspended_at`), fora do limite diário (`usage_days`) ou no horário de descanso, também não. O responsável precisa de uma verificação de idade aprovada (`users.age_verified_at` e `age_verified_adult`). Rotas: `GET /api/auth/registration-rules`, `GET`/`POST /api/auth/guardian`, `GET`/`POST /api/me/age-check`, `POST /api/age-checks/callback`, `GET /api/me/guardian`, `POST /api/me/guardian/invite`, `GET`/`POST /api/me/usage` e `/api/guardian/minors/**`.
- **Menores, proteções (V22):** `qv_visible_to(pessoa, quem_vê)` diz se alguém pode ver um menor (ele mesmo, quem ele aceitou, quem ele segue ou pediu para seguir, o responsável e a moderação). Vale para a busca de pessoas, as listas de seguidores, as respostas em quests de outras pessoas, os avisos, a foto e a bio. Mídia de menor nasce com `review_status = 'pending'`; `labs.had_minor` esconde o replay de quem não participou. Rotas da moderação: `GET /api/mod/media`, `POST /api/mod/media/{image|video}/{id}` (`approve`, `reject`, `block`) e `GET /api/mod/transparency` (também `.csv`).

---

## Níveis de profundidade

| Nível na interface | Valor no banco |
|---|---|
| Superfície | `surface` |
| Órbita | `orbit` |
| Mergulho | `deep_dive` |
| Abismo | `abyss` |

---

## O que acontece ao apagar

| Ao apagar... | Acontece com... |
|---|---|
| Um usuário | `follows`, `user_blocks`, `reactions`, `lab_participants`, `notifications` e `guardian_consents` dele são apagados (`CASCADE`) |
| Um usuário | Notificações que ele gerou para outros ficam sem autor (`SET NULL`) |
| Um usuário | Quests e contribuições dele **impedem** a exclusão: devem ser escondidas ou tratadas antes |
| Uma contribuição | Suas fontes e reações são apagadas |
| Uma quest | Suas ligações e áreas são apagadas |
| Um laboratório | Seus participantes e eventos são apagados |
| Uma imagem em uso | O banco **impede**: `quests.image_id` e `users.avatar_id` apontam para ela. A limpeza só apaga imagens soltas |

---

## Índices importantes

| Índice | Atende |
|---|---|
| `quests (author_id, id DESC)` | Feed: quests mais recentes de quem você segue |
| `contributions (quest_id, depth_level, think_count DESC)` parcial | Página da quest: melhores contribuições visíveis por nível |
| `follows (followed_id)` | "Quem me segue" |
| `quest_links (to_quest_id)` | "Quais quests levam até esta" |
| `quests (lower(title))` GIN com `pg_trgm`, parcial, só visíveis | Busca de quest por parte do título |
| `contributions (author_id, id DESC)` parcial, só visíveis | Respostas de uma pessoa no perfil e no feed "Seguindo" (substitui `ix_contributions_author`) |
| `follows (follower_id, created_at DESC)` | Lista de quem a pessoa segue e feed "Seguindo" |
| `labs (created_at)` parcial, só `live` | Laboratórios ao vivo agora |
| `labs (host_id)` único parcial, só `live` | Uma sala ao vivo por pessoa (`ux_labs_live_host`, V7) |
| `reports (created_at)` parcial, só pendentes | Fila de moderação |
| `reports (reporter_id, target_type, target_id)` único parcial, só abertas | Uma denúncia aberta por pessoa e alvo (V8) |
| `reports (reporter_id, created_at)` | Limite diário de denúncias (V8) |
| `user_blocks (blocked_id)` | "Quem me bloqueou", para esconder nos dois sentidos (V8) |
| `moderation_actions (created_at DESC)` | Histórico da moderação (V8) |
| `notifications (user_id, created_at DESC)` parcial, só não lidas | Contador do sininho |
| `media (owner_id, created_at DESC)` | Limite diário de imagens e limpeza das soltas (V9) |
| `quests (image_id)` e `users (avatar_id)` parciais, só preenchidos | Saber se uma imagem está em uso (V9) |
| `users (lower(username))` e `users (lower(display_name))` GIN com `pg_trgm` | Busca de pessoas no Explorar (V10) |

---

## Cuidados

- **Nunca editar o banco direto em produção.** Toda mudança de estrutura entra por uma nova migração do Flyway (`V2__...`, `V3__...`).
- **Nunca alterar uma migração que já rodou.** Crie uma nova.
- **No `V1__init.sql`, não usar `IF NOT EXISTS`:** o Flyway já controla o que rodou.
- **`TRUNCATE` só no banco local**, e sem incluir a tabela `areas`.
- **`lab_events` é a tabela que mais vai crescer.** Quando ficar grande, a solução é particionar por período.
