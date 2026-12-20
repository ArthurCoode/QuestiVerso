# Operação do QuestiVerso

Como saber se o sistema está de pé, onde ver os erros e o que configurar ao colocar no ar.

## Saúde do sistema

- `GET /api/system/health` responde `{"status":"UP"}` quando o backend e o banco estão funcionando, e `503` quando algo caiu. Não mostra detalhes.
- `GET /api/system/health/liveness` (o processo está vivo) e `GET /api/system/health/readiness` (pronto para receber pedidos) servem para a plataforma de hospedagem reiniciar o backend.
- Pelo domínio do site (`https://questi-verso.vercel.app/api/system/health`) o pedido passa pelo front, pelo backend e pelo banco. É esse endereço que um monitor de disponibilidade deve chamar, a cada 1 a 5 minutos, avisando por e-mail quando falhar duas vezes seguidas (UptimeRobot, Better Stack ou o monitor da própria hospedagem).

## Monitor no Grafana

A pasta `monitoring/` tem três serviços, cada um com seu `Dockerfile`:

- **Prometheus** lê as métricas do backend a cada 15 segundos (`/api/system/prometheus`, com `Authorization: Bearer <METRICS_TOKEN>`) e guarda 30 dias.
- **Blackbox** abre o `/api/system/health` pelo domínio do site a cada minuto, como uma pessoa faria, e mede o tempo e o certificado HTTPS.
- **Grafana** mostra o painel "QuestiVerso" (página inicial) e manda os alertas por e-mail pelo SMTP do Resend.

O painel tem cinco partes: **Agora** (site, backend, pedidos, erros, tempo de resposta, certificado e os totais da comunidade), **Tráfego** (pedidos por resultado, tempos, rotas mais usadas e mais lentas), **Erros e abusos** (5xx por rota, recusas por motivo, logins, erros do navegador), **Comunidade** (cadastros, quests, respostas, reações, laboratórios, imagens e denúncias por hora, laboratório ao vivo, espaço das imagens) e **Backend e banco por dentro** (memória, CPU, conexões com o banco, coleta de lixo, threads, tempo no ar).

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
| Denúncias acumuladas | mais de 10 itens esperando a moderação por 1 hora | aviso |

O painel e os alertas são arquivos do repositório: mudanças feitas na tela do Grafana não ficam. Para mudar, edite `monitoring/grafana/dashboards/questiverso.json` ou `monitoring/grafana/provisioning/alerting/rules.yaml` e publique de novo.

Pedidos recusados pela segurança antes de chegar a uma rota (por exemplo, sem CSRF) aparecem com a rota `UNKNOWN`.

### No seu computador

1. Copie `monitoring/.env.example` para `monitoring/.env` e preencha. O `METRICS_TOKEN` precisa ser igual ao do `.env` do backend.
2. Com o backend rodando, em `monitoring/`: `docker compose up -d --build`.
3. Abra `http://localhost:3300` e entre com `GF_SECURITY_ADMIN_USER` e `GF_SECURITY_ADMIN_PASSWORD`. O Prometheus fica em `http://localhost:9090` (em **Status > Target health** os quatro alvos devem estar `UP`).
4. Para desligar: `docker compose down` (os dados ficam nos volumes; `down -v` apaga).

### Na Railway (quando o backend estiver lá)

Crie três serviços a partir deste repositório, cada um com o **Root Directory** apontando para a pasta do serviço:

| Serviço | Root Directory | Variáveis | Volume |
|---|---|---|---|
| `blackbox` | `monitoring/blackbox` | nenhuma | não |
| `prometheus` | `monitoring/prometheus` | `METRICS_TOKEN`, `BACKEND_METRICS_TARGET=<backend>.railway.internal:8080`, `SITE_HEALTH_URL=https://<dominio>/api/system/health`, `BLACKBOX_TARGET=blackbox.railway.internal:9115`, `MONITORING_ENVIRONMENT=producao`, `RAILWAY_RUN_UID=0` | `/prometheus` |
| `grafana` | `monitoring/grafana` | `PROMETHEUS_URL=http://prometheus.railway.internal:9090`, `GF_SECURITY_ADMIN_USER`, `GF_SECURITY_ADMIN_PASSWORD`, `GF_SERVER_ROOT_URL`, `GF_SMTP_PASSWORD`, `GF_SMTP_FROM_ADDRESS`, `ALERT_EMAIL`, `RAILWAY_RUN_UID=0` | `/var/lib/grafana` |

- Só o Grafana ganha domínio público. O Prometheus e o Blackbox ficam só na rede privada da Railway.
- `RAILWAY_RUN_UID=0` deixa o Prometheus e o Grafana escreverem no volume.
- No backend, configure o mesmo `METRICS_TOKEN`.
- O e-mail dos alertas sai pelo Resend: `GF_SMTP_PASSWORD` é a chave da API. Antes do domínio verificado, o remetente `onboarding@resend.dev` só entrega para o e-mail dono da conta do Resend.
- Um monitor que roda na mesma Railway não avisa se a própria Railway cair. Mantenha também um monitor externo gratuito (UptimeRobot) no `/api/system/health`.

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
| `SITE_URL` | front | Domínio público, para canônicos e sitemap |
| `LEGAL_CONTROLLER` | front | Quem responde pelos dados, nos Termos e na Política |
| `PRIVACY_CONTACT_EMAIL` | front | Contato de privacidade e de contestação da moderação |
| `GOOGLE_SITE_VERIFICATION`, `BING_SITE_VERIFICATION` | front | Verificação nos buscadores |

Gere o `PROXY_SECRET` com, por exemplo, `openssl rand -hex 32`. Nunca o coloque no código nem nos docs.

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
