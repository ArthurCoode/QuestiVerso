# Operação do QuestiVerso

Como saber se o sistema está de pé, onde ver os erros e o que configurar ao colocar no ar.

## Saúde do sistema

- `GET /api/system/health` responde `{"status":"UP"}` quando o backend e o banco estão funcionando, e `503` quando algo caiu. Não mostra detalhes.
- `GET /api/system/health/liveness` (o processo está vivo) e `GET /api/system/health/readiness` (pronto para receber pedidos) servem para a plataforma de hospedagem reiniciar o backend.
- Pelo domínio do site (`https://questi-verso.vercel.app/api/system/health`) o pedido passa pelo front, pelo backend e pelo banco. É esse endereço que um monitor de disponibilidade deve chamar, a cada 1 a 5 minutos, avisando por e-mail quando falhar duas vezes seguidas (UptimeRobot, Better Stack ou o monitor da própria hospedagem).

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

## Pedidos de privacidade por e-mail

- Cópia dos dados e exclusão a pessoa faz sozinha em Configurações. Se ela não conseguir entrar, confirme a identidade pelo e-mail da conta antes de agir.
- Prazo da LGPD: até 15 dias para a resposta completa.
