# Operação do QuestiVerso

Como saber se o sistema está de pé, onde ver os erros e o que configurar ao colocar no ar.

## Saúde do sistema

- `GET /api/system/health` responde `{"status":"UP"}` quando o backend e o banco estão funcionando, e `503` quando algo caiu. Não mostra detalhes.
- `GET /api/system/health/liveness` (o processo está vivo) e `GET /api/system/health/readiness` (pronto para receber pedidos) servem para a plataforma de hospedagem reiniciar o backend.
- Pelo domínio do site (`https://questi-verso.vercel.app/api/system/health`) o pedido passa pelo front, pelo backend e pelo banco. É esse endereço que um monitor de disponibilidade deve chamar, a cada 1 a 5 minutos, avisando por e-mail quando falhar duas vezes seguidas (UptimeRobot, Better Stack ou o monitor da própria hospedagem).

## Monitor no Grafana

Em produção o monitor fica no **Grafana Cloud gratuito** (seção "No Grafana Cloud"), para não pagar três serviços sempre ligados na Railway. No seu computador, a pasta `monitoring/` sobe o mesmo painel e os mesmos alertas com três serviços, cada um com seu `Dockerfile`:

- **Prometheus** lê as métricas do backend a cada 15 segundos (`/api/system/prometheus`, com `Authorization: Bearer <METRICS_TOKEN>`) e guarda 30 dias.
- **Blackbox** abre o `/api/system/health` pelo domínio do site a cada minuto, como uma pessoa faria, e mede o tempo e o certificado HTTPS.
- **Grafana** mostra o painel "QuestiVerso" (página inicial) e manda os alertas por e-mail pelo SMTP do Resend.

O painel tem sete partes: **Agora** (site, backend, pedidos, erros, tempo de resposta, certificado e os totais da comunidade), **Tráfego** (pedidos por resultado, tempos, rotas mais usadas e mais lentas), **Erros e abusos** (5xx por rota, recusas por motivo, logins, erros do navegador), **Comunidade** (cadastros, quests, respostas, reações, laboratórios, imagens e denúncias por hora, laboratório ao vivo), **Arquivos e backup** (espaço de imagens e vídeos, vídeos em conversão e falhas, vídeos por hora, idade do último backup), **Proteção de menores** (denúncia prioritária mais antiga, mídia de adolescentes esperando revisão, arquivos bloqueados) e **Backend e banco por dentro** (memória, CPU, conexões com o banco, coleta de lixo, threads, tempo no ar).

Alertas (todos por e-mail; os críticos repetem a cada hora, os outros a cada 4 horas, e chega outro e-mail quando resolve):

| Alerta | Quando | Gravidade |
|---|---|---|
| Site fora do ar | `/api/system/health` falha pelo domínio por 2 minutos | crítico |
| Backend não responde ao monitor | o Prometheus não lê o backend por 3 minutos | crítico |
| Muitos erros do servidor | mais de 5% dos pedidos com erro 5xx por 5 minutos | crítico |
| Site lento | p95 acima de 1 segundo por 10 minutos | aviso |
| Pedidos esperando o banco | mais de 2 pedidos esperando conexão por 5 minutos | aviso |
| Memória do backend quase cheia | acima de 90% por 10 minutos | aviso |
| Certificado perto de vencer | menos de 14 dias | aviso |
| Muitas senhas erradas | mais de 100 logins recusados em 10 minutos | aviso |
| Denúncia esperando a moderação | qualquer denúncia aberta (o e-mail se repete a cada 4 horas até a fila esvaziar) | aviso |
| Backup do banco atrasado | a cópia mais recente tem mais de 26 horas, ou não há nenhuma, por 30 minutos | crítico |
| Vídeos falhando na conversão | mais de 3 falhas em 24 horas | aviso |
| Vídeos presos na conversão | mais de 5 esperando por 30 minutos | aviso |
| Denúncia envolvendo menor sem resposta | uma denúncia prioritária aberta há mais de 24 horas | crítico |
| Imagens e vídeos esperando revisão | qualquer arquivo esperando por mais de 1 hora | aviso |

Limites revisados para o lançamento (20/12/2026): servem para a fase de até alguns milhares de pessoas. Com poucos pedidos por minuto, uma porcentagem de erros oscila muito, por isso o alerta de 5xx espera 5 minutos; o "Site lento" usa 1 segundo porque o p95 medido no teste de carga ficou abaixo de 100 ms. Reveja depois do primeiro mês com números reais.

O painel e os alertas são arquivos do repositório. Para mudar, edite `monitoring/grafana/dashboards/questiverso.json` ou `monitoring/grafana/provisioning/alerting/rules.yaml`. No seu computador, `docker compose up -d --build`; no Grafana Cloud, rode o `monitoring/cloud/import.py` de novo (ele substitui o que existe).

Pedidos recusados pela segurança antes de chegar a uma rota (por exemplo, sem CSRF) aparecem com a rota `UNKNOWN`.

### No seu computador

1. Copie `monitoring/.env.example` para `monitoring/.env` e preencha. O `METRICS_TOKEN` precisa ser igual ao do `.env` do backend.
2. Com o backend rodando, em `monitoring/`: `docker compose up -d --build`.
3. Abra `http://localhost:3300` e entre com `GF_SECURITY_ADMIN_USER` e `GF_SECURITY_ADMIN_PASSWORD`. O Prometheus fica em `http://localhost:9090` (em **Status > Target health** os quatro alvos devem estar `UP`).
4. Para desligar: `docker compose down` (os dados ficam nos volumes; `down -v` apaga).

### No Grafana Cloud (produção)

O plano gratuito guarda até 10 mil séries de métricas por 14 dias, o bastante para o QuestiVerso (o tempo dos pedidos usa 9 faixas fixas para caber com folga). Nada roda na Railway.

1. Crie a conta em grafana.com e um stack (região São Paulo, se houver, ou a mais próxima).
2. **Métricas do backend**: em Connections, adicione a integração **Metrics Endpoint**. Nome do scrape job: `questiverso-backend` (precisa ser esse nome: o painel e os alertas filtram por ele). URL: `https://api.<dominio>/api/system/prometheus`. Autenticação **Bearer** com o `METRICS_TOKEN` (sem a palavra "Bearer"). Intervalo de 1 minuto. Use "Test connection" antes de salvar.
3. **Site no ar e certificado**: em Testing & synthetics > Synthetics, crie um teste HTTP com job `site-health`, endereço `https://<dominio>/api/system/health`, a cada 1 minuto, de 2 ou 3 locais (inclua São Paulo). Ele gera o `probe_success` e o `probe_ssl_earliest_cert_expiry` que o painel e os alertas usam.
4. **Painel e alertas**: em Administration > Users and access > Service accounts, crie uma conta de serviço com papel **Admin** e um token. No seu computador, na raiz do repositório:

   ```
   python -m pip install pyyaml
   GRAFANA_URL=https://<stack>.grafana.net GRAFANA_TOKEN=<token> ALERT_EMAIL=<seu e-mail> python monitoring/cloud/import.py
   ```

   No PowerShell, defina antes `$env:GRAFANA_URL`, `$env:GRAFANA_TOKEN` e `$env:ALERT_EMAIL`. O script importa o painel "QuestiVerso", o contato de e-mail, a política de avisos e os 14 alertas, trocando a fonte de dados pela do Grafana Cloud. No alerta "Backend não responde ao monitor", ele usa a presença das métricas do backend em vez do `up`, que a integração não garante. O e-mail dos alertas sai pelo próprio Grafana Cloud, sem SMTP. Apague o token depois.
5. Confira em Dashboards > QuestiVerso se os números aparecem e mande um alerta de teste (Alerting > Contact points > Test).
6. Mantenha também o UptimeRobot no `/api/system/health`: um segundo monitor, de outra empresa, avisa se o próprio Grafana Cloud falhar.

Se um dia preferir hospedar o monitor, os três serviços de `monitoring/` sobem em qualquer lugar com Docker (Prometheus com `METRICS_TOKEN`, `BACKEND_METRICS_TARGET`, `SITE_HEALTH_URL` e `BLACKBOX_TARGET`; Grafana com `PROMETHEUS_URL`, `GF_SECURITY_ADMIN_*`, `GF_SMTP_*` e `ALERT_EMAIL`).

## Rotina da moderação

- **Quando olhar a fila:** 2 vezes por dia (manhã e noite), em `/moderacao`, e sempre que chegar o e-mail "Denúncia esperando a moderação". Meta: responder cada denúncia em até 24 horas; denúncias que envolvem adolescentes têm alerta crítico próprio.
- **O alerta chega na primeira denúncia**, com até uns 7 minutos de atraso (os totais do banco são lidos a cada 5 minutos, o monitor lê a cada minuto e o e-mail espera 30 segundos para juntar alertas), e se repete a cada 4 horas enquanto houver denúncia aberta.
- **Imagens e vídeos:** com "Revisar toda mídia antes de aparecer" ligado (padrão do lançamento), todo arquivo novo espera na aba Imagens e vídeos. Aprove ou bloqueie junto com a fila de denúncias.

## Interruptores do site

Na aba **Equipe** de `/moderacao`, só a administração vê quatro interruptores. A mudança vale na hora, sem reiniciar nada, e fica registrada com quem mudou e quando (`site_setting_changes`).

| Interruptor | Desligado | Padrão |
|---|---|---|
| Laboratórios ao vivo | encerra na hora todos os laboratórios ao vivo, recusa conexões e não deixa abrir nem iniciar laboratórios; os replays continuam | ligado |
| Cadastro aberto | `/cadastro` mostra "Cadastro fechado" e a API recusa contas novas; quem já tem conta entra normalmente | ligado |
| Vídeos | ninguém envia vídeo novo; os publicados continuam | ligado |
| Revisar toda mídia antes de aparecer | (ligado) toda imagem e todo vídeo novo só aparece para os outros depois de aprovado | ligado (`REVIEW_ALL_MEDIA`) |

Os padrões só valem até a primeira mudança pelo painel. Em caso de ataque: desligue o interruptor do recurso atacado primeiro, depois investigue.

## Consumo do servidor

O backend foi ajustado para gastar pouco num servidor pequeno:

- **JVM**: usa até 75% da memória do contêiner (`-XX:MaxRAMPercentage=75`) e reinicia sozinha se a memória acabar (`-XX:+ExitOnOutOfMemoryError`). Para mudar, defina `JDK_JAVA_OPTIONS` na Railway.
- **Virtual threads**: cada pedido roda numa virtual thread, que custa quase nada enquanto espera o banco ou o R2.
- **Banco**: até 5 conexões (`DB_POOL_SIZE`). Se o alerta "Pedidos esperando o banco" disparar com frequência, aumente para 8 ou 10.
- **Imagens e vídeos**: o backend confere quem pode ver e responde com um redirecionamento para um link assinado do R2, que vale por até 1 hora e fica igual dentro de cada meia hora (o navegador aproveita o cache). Os bytes saem direto do R2, que não cobra tráfego de saída, sem passar pela Railway nem pela Vercel. Sem R2, o backend continua entregando os arquivos como antes. As legendas continuam saindo do backend.
- **Situação da conta**: o backend guarda por até 30 segundos se a conta existe e se está suspensa, em vez de perguntar ao banco a cada pedido. Suspender ou excluir pela moderação vale na hora nesta instância; com mais de uma instância, pode levar até 30 segundos nas outras.
- **Vídeos**: uma conversão por vez (`VIDEO_WORKERS`), com 2 núcleos (`VIDEO_THREADS`) e prioridade baixa, para o site não ficar lento enquanto um vídeo converte.
- **Tarefas e métricas**: os totais do banco são contados a cada 5 minutos, as sessões vencidas saem a cada 10 minutos, as respostas em texto saem comprimidas e o tempo dos pedidos usa 9 faixas fixas.
- **Front**: as áreas ficam em cache por 1 hora e o sino pergunta por avisos no máximo a cada 15 segundos ao trocar de página (e a cada minuto com a aba aberta).

## Erros

- **Código do pedido:** todo pedido ao backend recebe um código de 12 caracteres, devolvido no cabeçalho `X-Request-Id` e escrito em cada linha de log daquele pedido.
- **Erro inesperado no backend:** a pessoa vê "Algo deu errado do nosso lado. Tente de novo em instantes. Se continuar, informe o código abc123def456." O log tem a pilha completa com o mesmo código. Para achar: procure o código nos logs do backend.
- **Erro em página do front (servidor):** o `instrumentation.ts` escreve uma linha JSON (`"service":"questiverso-frontend"`) com mensagem, rota e `digest` nos logs da Vercel. A tela de erro mostra o mesmo `digest` para a pessoa informar.
- **Erro no navegador:** a tela de erro e o `ErrorReporter` mandam para `POST /api/client-errors` (até 5 por página aberta e 20 por IP a cada 10 minutos). Aparecem nos logs do backend como `Browser error (render|unhandled|rejection) on /caminho: mensagem digest=...`.
- **Formato dos logs:** com o perfil `prod` (já ligado no `Dockerfile`) o backend escreve JSON no formato ECS, uma linha por evento, pronto para filtrar por `requestId`, nível ou classe no painel da hospedagem. Fora dele, o formato normal com o código entre colchetes.

## Variáveis de ambiente

| Variável | Onde | Para quê |
|---|---|---|
| `POSTGRES_*` | backend | Banco de dados |
| `METRICS_TOKEN` | backend e Prometheus, mesmo valor | Libera as métricas em `/api/system/prometheus`; sem ele ficam fechadas |
| `RESEND_API_KEY` | backend | Envio dos e-mails de confirmação e de senha. Vazio: o e-mail sai só no log |
| `MAIL_FROM` | backend | Remetente, de um domínio verificado no Resend |
| `SITE_URL` | backend e front | No backend, monta os links dos e-mails |
| `PROXY_SECRET` | backend e front, mesmo valor | O front informa o IP real de quem acessa; sem ele, os limites por IP valem para o IP do servidor do front |
| `BACKEND_URL` | front | Endereço do backend usado pelo front |
| `LAB_SOCKET_URL` | front | Endereço do WebSocket do laboratório |
| `SESSION_COOKIE_DOMAIN` | backend | Domínio do cookie de sessão, sem `www` nem `api` (`<dominio>`). Sem ele, quem está logado entra como visitante no laboratório ao vivo, porque o cookie não chega a `api.<dominio>`. Obrigatório em produção |
| `LAB_ALLOWED_ORIGINS` | backend | Origens extras que podem abrir o laboratório ao vivo, separadas por vírgula (por exemplo `https://www.<dominio>`). O `SITE_URL` sempre pode. Vazio: em produção só o `SITE_URL`; no seu computador, `localhost` |
| `SITE_URL` | front | Domínio público, para canônicos e sitemap |
| `LEGAL_CONTROLLER` | front | Quem responde pelos dados, nos Termos e na Política |
| `PRIVACY_CONTACT_EMAIL` | front | Contato de privacidade e de contestação da moderação |
| `GOOGLE_SITE_VERIFICATION`, `BING_SITE_VERIFICATION` | front | Verificação nos buscadores |
| `S3_ENDPOINT`, `S3_BUCKET`, `S3_ACCESS_KEY_ID`, `S3_SECRET_ACCESS_KEY`, `S3_REGION` | backend | Imagens e vídeos no Cloudflare R2. Vazio: imagens no banco e vídeo desligado |
| `STORAGE_LOCAL_DIR` | backend | Pasta do disco para vídeos no seu computador, quando não há R2 |
| `REDIS_URL` | backend | Laboratório ao vivo e limites por IP divididos entre várias instâncias. Vazio: uma instância só |
| `BACKUP_BUCKET` | backend e tarefa de backup | Bucket das cópias do banco. No backend, só para o monitor mostrar a idade da última cópia |
| `DB_POOL_SIZE` | backend | Máximo de conexões com o banco. Padrão 5 |
| `VIDEO_WORKERS`, `VIDEO_THREADS` | backend | Conversões de vídeo ao mesmo tempo (padrão 1) e núcleos por conversão (padrão 2) |
| `READINESS_CHECK` | backend | `true` (padrão): com o perfil `prod`, o backend não sobe se faltar `SITE_URL` em https, `SESSION_COOKIE_DOMAIN` que cubra o `SITE_URL`, `PROXY_SECRET`, `RESEND_API_KEY`, `METRICS_TOKEN` ou `S3_*`. O `docker-compose.yml` local usa `false` |
| `REVIEW_ALL_MEDIA` | backend | Valor inicial de "Revisar toda mídia antes de aparecer" (padrão `true`). Depois da primeira mudança na aba Equipe, vale o que estiver lá |
| `MINORS_ENABLED`, `MINORS_MINIMUM_AGE` | backend | Cadastro de menores com autorização do responsável. Fica `false` até a revisão jurídica |
| `AGE_VERIFICATION_PROVIDER` | backend | Serviço que confirma a idade do responsável: `none` (padrão, desligado) ou o nome de um adaptador. `test` só fora de produção. Com `MINORS_ENABLED=true` em produção, precisa ser um serviço real |

Gere o `PROXY_SECRET` com, por exemplo, `openssl rand -hex 32`. Nunca o coloque no código nem nos docs.

## Armazenamento no Cloudflare R2

1. No painel da Cloudflare, em R2, crie um bucket (por exemplo `questiverso`) na região automática.
2. Em R2 > Manage API tokens, crie um token com permissão "Object Read & Write" só para esse bucket. Copie o Access Key ID e o Secret Access Key para o `.env` (`S3_ACCESS_KEY_ID`, `S3_SECRET_ACCESS_KEY`). O endpoint é `https://<ID_DA_CONTA>.r2.cloudflarestorage.com`.
3. CORS do bucket, para o navegador enviar o vídeo direto para o R2 (R2 > bucket > Settings > CORS policy):

   ```json
   [{ "AllowedOrigins": ["https://<dominio>"], "AllowedMethods": ["PUT"], "AllowedHeaders": ["content-type"], "MaxAgeSeconds": 3600 }]
   ```

   A origem tem de ser exatamente o `SITE_URL` (com `https://` e sem barra no fim). Se o site também abrir em `www.<dominio>`, coloque as duas. Com a origem errada, o envio de vídeo falha no navegador.
4. O bucket fica privado: o backend confere se a quest está visível e só então redireciona para um link assinado que vale por até 1 hora (seção "Consumo do servidor"). O `<img>` e o `<video>` seguem o redirecionamento sem precisar de CORS.
5. Imagens antigas: com o R2 configurado, o backend move as imagens que estão no banco para o bucket, 20 por minuto (`questiverso.storage.migrate-images`). O painel de conteúdo mostra o espaço usado em `images_bytes` e `videos_bytes`.
6. Arquivos apagados entram na tabela `media_trash` e saem do bucket a cada 10 minutos.

## Vídeos

- O navegador pede uma autorização de envio (`POST /api/videos`), manda o arquivo direto para o R2 e avisa o backend (`/complete`).
- O backend baixa o original, converte com o ffmpeg para MP4 H.264 de até 1280 px, sem metadados (como a localização), gera a capa em JPEG e apaga o original. Duas conversões rodam ao mesmo tempo, no máximo.
- Limites: 100 MB, 3 minutos, 5 vídeos por pessoa por dia, formatos MP4, WebM e MOV. A legenda é um arquivo .vtt ou .srt de até 100 KB.
- O ffmpeg já vem na imagem Docker do backend. Sem ffmpeg ou sem armazenamento, o envio de vídeo fica desligado e o botão avisa.
- Vídeos enviados e não usados em uma quest em 24 horas são apagados.

## Redis e várias instâncias

- Com `REDIS_URL` vazio, o backend roda numa instância só, como antes.
- Na Railway: adicione o serviço Redis ao projeto e use a variável `REDIS_URL` que ele cria (referência `${{Redis.REDIS_URL}}`).
- Com Redis, os limites por IP ficam em `qv:limit:*` e o laboratório troca mensagens pelo canal `qv:labs`, então duas ou mais instâncias do backend atendem a mesma sala.

## Perfil privado e menores

- Perfil privado: quests, respostas e listas de seguidores só para quem a pessoa aceitar. As respostas dela em quests de outras pessoas continuam visíveis para quem vê aquela quest. A moderação vê tudo o que foi denunciado.
- Mantenha `MINORS_ENABLED=false` até um advogado revisar o fluxo e os Termos (etapa 23, em `docs/juridico-menores.md`). Com ele desligado, a idade mínima continua 18 anos e as seções de adolescentes dos Termos, da Política e de `/seguranca` não aparecem.

### Como funciona o fluxo de menores

1. Quem tem entre `MINORS_MINIMUM_AGE` e 17 anos informa nome e e-mail de um responsável no cadastro. O responsável recebe o link `/autorizar?codigo=...`, válido por 7 dias. Até ele autorizar, a conta lê mas não publica.
2. O responsável entra com a própria conta (ou cria uma) e confirma que tem 18 anos ou mais pelo serviço de `AGE_VERIFICATION_PROVIDER`. O QuestiVerso guarda só o resultado em `age_checks` e `users.age_verified_*`.
3. Ao autorizar, nasce o vínculo em `guardian_links`. Um adulto acompanha até 10 adolescentes. O adolescente pode reenviar o convite em Configurações (até 3 por dia).
4. No painel `/responsavel`, o responsável vê o que foi publicado, o tempo de uso e os seguidores; aprova pedidos para seguir; define limite diário (15 min a 8 h) e horário de descanso (padrão 22h às 7h); pausa a conta; baixa os dados; exclui a conta.
5. Tudo fica no histórico `consent_events`, que aparece no painel e na exportação de dados.
6. Às 3h15 (horário de Brasília), quem fez 18 anos perde o vínculo sozinho, e os minutos de uso com mais de 90 dias são apagados.

### Proteções da conta de adolescente

- Sempre privada. Não aparece na busca de pessoas nem nas listas de seguidores para quem não é aprovado, não mostra foto e bio para desconhecidos, e as respostas em quests de outras pessoas só aparecem para quem foi aprovado (função `qv_visible_to` no banco).
- Só entra em laboratórios ao vivo de quem segue. Laboratório que teve um adolescente editando não tem replay público.
- Imagens e vídeos enviados por adolescentes ficam "em análise" até a moderação aprovar na aba **Mídia** de `/moderacao`.
- Bloquear um arquivo guarda o SHA-256 do original em `blocked_files`: o mesmo arquivo é recusado em qualquer envio futuro, de qualquer pessoa.
- Denúncias sobre conteúdo de adolescentes, sobre laboratórios com adolescentes ou com o motivo "Segurança de menores" vão para o topo da fila com o selo "Prioridade: adolescente", e o alerta dispara depois de 24 horas.
- O feed "Para você" ordena só por data e não usa sinais pessoais, para ninguém.

### Relatório de transparência

Na aba **Transparência** de `/moderacao`, escolha o período e baixe o CSV (`/api/mod/transparency.csv`). Ele traz denúncias por motivo, denúncias encerradas, ações da moderação e os números de proteção de menores, sem dados pessoais. Publique um por semestre.

### Serviço de verificação de idade

O código chama o serviço pela interface `AgeVerifier` (pacote `guardian`). Para ligar um serviço real:

1. Escolha o fornecedor (ver `docs/juridico-menores.md`).
2. Crie uma classe que implemente `AgeVerifier`: `start` pede uma sessão ao fornecedor e devolve o endereço para onde a pessoa vai; `read` confere a assinatura do retorno em `POST /api/age-checks/callback` e devolve o resultado.
3. Registre o nome dela em `AgeVerifierConfig` e use esse nome em `AGE_VERIFICATION_PROVIDER`.

## Termos e Política de Privacidade

- O texto fica em `frontend/src/app/termos/page.tsx` e `frontend/src/app/privacidade/page.tsx`.
- Ao mudar algo importante: troque a data em `frontend/src/lib/legal.ts` (`TERMS_VERSION` e `TERMS_DATE`) e em `backend/.../privacy/Terms.java` (`CURRENT_VERSION`), com o mesmo valor. No próximo acesso, cada pessoa vê a tela "Atualizamos nossos termos" e precisa aceitar para continuar.
- Os textos foram escritos para o lançamento fechado e devem ser revisados por um advogado antes da abertura ao público.

## E-mails

- Saem pelo Resend (`mail/ResendMailer`) depois que a transação termina; uma falha de envio fica no log ("Could not send the email") e não desfaz o cadastro.
- Para verificar o domínio: no Resend, em Domains, adicione o domínio e crie os registros DNS que ele mostrar (SPF, DKIM e, de preferência, DMARC). Depois troque `MAIL_FROM` para `QuestiVerso <nao-responda@seu-dominio>`.
- No seu computador, sem `RESEND_API_KEY`, o texto do e-mail com o link aparece no log do backend.

## Pedidos de privacidade por e-mail

- Quem esqueceu a senha recupera sozinho em `/esqueci-a-senha`.
- Cópia dos dados e exclusão a pessoa faz sozinha em Configurações. Se ela não conseguir entrar, confirme a identidade pelo e-mail da conta antes de agir.
- Prazo da LGPD: até 15 dias para a resposta completa.

## Backup do banco

A pasta `ops/backup` tem uma imagem com `pg_dump` 18 e o `aws-cli`:

- `backup.sh` (padrão da imagem): faz a cópia em formato próprio do PostgreSQL, compactada, confere se ela abre (`pg_restore --list`), envia para `s3://$BACKUP_BUCKET/postgres/questiverso-<data>.dump` e apaga as cópias com mais de `BACKUP_KEEP_DAYS` dias (padrão 30). A cópia recém-enviada nunca é apagada.
- `restore.sh [arquivo]`: baixa a cópia escolhida (ou a mais recente) e restaura no banco de `PGHOST`/`PGDATABASE`. Só roda com `CONFIRM_RESTORE=<nome do banco>`, porque apaga e recria as tabelas.

Variáveis: `PGHOST`, `PGPORT`, `PGUSER`, `PGPASSWORD`, `PGDATABASE`, `S3_ENDPOINT`, `BACKUP_BUCKET`, `AWS_ACCESS_KEY_ID`, `AWS_SECRET_ACCESS_KEY` (um token do R2 com acesso só ao bucket de backup) e, se quiser, `BACKUP_KEEP_DAYS`.

Na Railway: crie um serviço com **Root Directory** `ops/backup`, preencha as variáveis e, em **Settings > Cron Schedule**, use `0 6 * * *` (todo dia às 3h de Brasília). O serviço roda, termina e espera o próximo horário.

Restauração de teste (faça uma vez antes de abrir e depois a cada trimestre), num banco vazio, nunca no de produção:

```
docker build -t qv-backup ops/backup
docker run --rm --env-file backup.env -e PGHOST=<banco de teste> -e CONFIRM_RESTORE=<nome> --entrypoint restore.sh qv-backup
```

O backend com `BACKUP_BUCKET` lê o bucket a cada hora e publica `questiverso_backup_age_hours`; o alerta "Backup do banco atrasado" avisa quando a cópia passa de 26 horas.

## Teste de carga

`loadtest/questiverso.js` (k6) simula visitantes lendo o feed, quests, respostas, rituais e salas e, com `LOADTEST_EMAIL` e `LOADTEST_PASSWORD`, pessoas logadas lendo o feed seguindo e as notificações. Só faz leituras.

```
docker run --rm -e BASE_URL=https://api.<dominio> -e PEAK=30 -v "%cd%/loadtest:/scripts" grafana/k6 run /scripts/questiverso.js
```

`PEAK` é o número de visitantes ao mesmo tempo (as pessoas logadas são um terço disso), `RAMP` e `HOLD` mudam a subida (1 minuto) e o tempo no pico (3 minutos). Metas: menos de 1% de falhas, p95 do feed abaixo de 800 ms e da quest e respostas abaixo de 500 ms. Rode antes de abrir, num horário sem movimento, e acompanhe o painel do Grafana enquanto roda.

## Dia do lançamento (etapa 12.B)

Na ordem, marcando cada item:

1. **Domínio**: comprar e passar o DNS para a Cloudflare (o R2 e a detecção de abuso de imagens ficam no mesmo lugar).
2. **R2**: criar o bucket de arquivos (com o CORS da seção do R2, já com `https://<dominio>`) e o bucket `questiverso-backups`; criar dois tokens, um para cada bucket.
3. **Resend**: adicionar o domínio, criar os registros SPF, DKIM e DMARC na Cloudflare, esperar "Verified" e criar a chave de produção. `MAIL_FROM=QuestiVerso <ola@<dominio>>`.
4. **Railway, banco**: criar o PostgreSQL 18.
5. **Railway, backend**: serviço com Root Directory `backend`, domínio `api.<dominio>` e as variáveis: `POSTGRES_*`, `SITE_URL=https://<dominio>`, `SESSION_COOKIE_DOMAIN=<dominio>`, `PROXY_SECRET`, `METRICS_TOKEN` (novo, `openssl rand -hex 32`), `RESEND_API_KEY`, `MAIL_FROM`, `S3_*`, `BACKUP_BUCKET`. Se faltar algo, os logs dizem qual variável (`Production settings missing`).
6. **Railway, backup**: serviço `ops/backup` com o cron. Rodar uma vez na mão e fazer a restauração de teste.
7. **Grafana Cloud**: seguir a seção "No Grafana Cloud" (Metrics Endpoint, teste sintético e `monitoring/cloud/import.py`) e mandar um alerta de teste.
8. **Vercel**: domínio `<dominio>`, `SITE_URL`, `BACKEND_URL=https://api.<dominio>`, `LAB_SOCKET_URL=wss://api.<dominio>`, `PROXY_SECRET`, `LEGAL_CONTROLLER`, `PRIVACY_CONTACT_EMAIL`.
9. **Primeiro administrador**: depois de criar a sua conta no site, `UPDATE users SET role = 'admin' WHERE username = '<seu @>';` no banco de produção.
10. **Teste rápido em produção**: cadastro com e-mail real (o e-mail chega e confirma), quest com imagem e com vídeo, resposta, "Me fez pensar", seguir, notificação, laboratório aberto em dois aparelhos logados, denúncia e a fila em `/moderacao`, baixar meus dados.
11. **Teste de carga** com `PEAK=30`, olhando o Grafana.
12. **Buscadores**: Search Console e Bing com os códigos na Vercel, enviar `https://<dominio>/sitemap.xml`, medir com o Lighthouse.
13. **Monitor externo**: UptimeRobot no `https://<dominio>/api/system/health`.
