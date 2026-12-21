# Abrir o QuestiVerso para adolescentes (etapa 23)

> Roteiro do que depende de Arthur antes de ligar `MINORS_ENABLED=true`. O código das etapas 21 e 22 está pronto e desligado. Este documento não é parecer jurídico: ele organiza as perguntas para o advogado e as decisões que faltam.

## O que já está pronto

| Proteção | Onde |
|---|---|
| Idade mínima de 16 anos (`MINORS_MINIMUM_AGE`) e cadastro com nome e e-mail do responsável | Cadastro |
| Conta de adolescente não publica até o responsável autorizar | `guardian/MinorAccess` |
| Responsável autoriza com conta própria e verificação de idade aprovada | `/autorizar`, `guardian/AgeChecks` |
| Painel do responsável: atividade, tempo de uso, limite diário, horário de descanso, aprovar seguidores, pausar, baixar dados, excluir | `/responsavel` |
| Conta sempre privada, sem mensagens privadas, invisível para desconhecidos na busca e nas listas, sem foto e bio para desconhecidos | `qv_visible_to` (V22) |
| Respostas do adolescente em quests de outras pessoas só para quem ele aprovou | `ContributionService` |
| Laboratório ao vivo só de quem o adolescente segue; replay com adolescente não é público | `lab/LabRooms`, `labs.had_minor` |
| Imagens e vídeos de adolescentes revisados antes de aparecer; bloqueio de arquivo por SHA-256 | Aba Mídia de `/moderacao`, `blocked_files` |
| Denúncias com adolescente no topo da fila, alerta depois de 24 horas | `moderation/SafetyQueue`, Grafana |
| Feed sem perfilamento: "Para você" ordena só por data | `feed/FeedRepository` |
| Histórico do consentimento guardado e exportável | `consent_events`, exportação de dados |
| Vínculo termina sozinho aos 18 anos | `GuardianService.releaseAdults` |
| Relatório de transparência com CSV | Aba Transparência de `/moderacao` |
| Página `/seguranca` e seções de adolescentes nos Termos e na Política (aparecem só com o flag ligado) | Front |

## Perguntas para o advogado

Leve este documento, os textos de `/termos`, `/privacidade` e `/seguranca` (com `MINORS_ENABLED=true` num ambiente de teste) e o fluxo de cadastro e autorização.

### ECA Digital (Lei 15.211/2025)

1. O QuestiVerso é um "serviço de tecnologia da informação direcionado a crianças e adolescentes ou de acesso provável por eles"? Quais obrigações valem para uma rede de perguntas sem mensagens privadas e sem publicidade?
2. A verificação de idade feita só para o **responsável** basta, ou a lei pede também algum mecanismo de verificação para o **adolescente** (hoje ele informa a data de nascimento)?
3. O vínculo de contas (`guardian_links`) e o painel atendem ao que a lei pede de supervisão parental? Falta alguma ferramenta obrigatória?
4. As configurações padrão estão no nível mais protetivo exigido? Hoje: conta privada, descanso das 22h às 7h, responsável aprova seguidores, limite diário desligado. O limite diário precisa vir ligado?
5. Que procedimento a lei exige quando aparece conteúdo de exploração ou abuso sexual infantil: prazo de remoção, preservação de provas, comunicação a quais autoridades e em quanto tempo?
6. O relatório de transparência precisa ser publicado? Com que frequência e com quais números? O CSV atual (denúncias, ações, prioridade, arquivos bloqueados, contas de adolescentes, vínculos) cobre?
7. Há obrigação de nomear um representante ou canal específico para pedidos de responsáveis e autoridades?

### LGPD

8. A base legal para tratar dados do adolescente de 16 e 17 anos é o art. 14 com consentimento do responsável, ou outra? O consentimento do responsável precisa ser renovado em algum momento?
9. O que podemos guardar da verificação de idade do responsável? Hoje guardamos só o resultado, o fornecedor e a referência da sessão.
10. Por quanto tempo guardar `consent_events` depois que a conta é excluída ou que o adolescente faz 18 anos?
11. O responsável pode baixar e excluir os dados do adolescente sem a participação dele. Precisa avisar o adolescente? Ele pode se opor?
12. Os minutos de uso por dia (90 dias) e o histórico de atividade no painel são proporcionais?
13. A transferência de dados ao fornecedor de verificação de idade (talvez fora do Brasil) precisa de cláusula específica?

### Termos e Política

14. Os Termos podem ser aceitos pelo adolescente de 16 e 17 anos, ou precisam do aceite do responsável também? Hoje o adolescente aceita no cadastro e o responsável autoriza depois.
15. Quais cláusulas faltam para o responsável (uso do painel, responsabilidade pelo que autoriza)?
16. A página `/seguranca` cita 190, Disque 100, SaferNet e CVV. Está correto e suficiente?
17. Qual o texto certo para o e-mail de convite ao responsável (`mail/EmailTemplates.guardianConsent`)?

## Decisões que faltam

| Decisão | Opções | Quem decide |
|---|---|---|
| Fornecedor de verificação de idade | Serviço de verificação por documento e selfie, por estimativa facial, ou por dados bancários. Compare preço por verificação, onde os dados ficam, se o fornecedor apaga as imagens e se tem SDK web | Arthur, depois do advogado |
| Limite diário ligado por padrão | Hoje desligado; o responsável liga | Arthur e advogado |
| Idade mínima | 16 (atual) ou outra | Arthur e advogado |
| Quem modera a fila de adolescentes | Arthur sozinho no começo ou uma pessoa de plantão, com resposta em 24 horas | Arthur |

## Ligar o fornecedor de verificação

1. Contrate o fornecedor e pegue as credenciais de teste.
2. Escreva o adaptador no pacote `guardian` (passo a passo em `docs/operacao.md`, "Serviço de verificação de idade"). As credenciais vão só no `.env`.
3. Teste o fluxo completo no ambiente de teste com `AGE_VERIFICATION_PROVIDER=<nome>`.

## Beta fechado com famílias

1. Com `MINORS_ENABLED=true` só num ambiente de teste, convide 5 a 10 famílias conhecidas.
2. Peça que façam o fluxo inteiro: cadastro do adolescente, e-mail, conta do responsável, verificação, autorização, ajustes no painel.
3. Durante 2 semanas, acompanhe no Grafana a linha "Proteção de menores" e a fila de moderação.
4. Pergunte às famílias: entenderam o e-mail? O painel mostra o que esperavam? Os limites são fáceis de ajustar? O adolescente se sentiu vigiado demais?
5. Ajuste textos e padrões com o que aprender.

## No dia de ligar

1. Textos revisados pelo advogado aplicados em `/termos`, `/privacidade`, `/seguranca` e no e-mail de convite.
2. Nova versão dos Termos: `TERMS_VERSION` e `TERMS_DATE` em `frontend/src/lib/legal.ts` e `CURRENT_VERSION` em `backend/.../privacy/Terms.java`, com a mesma data.
3. `AGE_VERIFICATION_PROVIDER` com o fornecedor real. O backend em produção não sobe com `none` ou `test` quando `MINORS_ENABLED=true` (`config/ProductionReadiness`).
4. `MINORS_ENABLED=true` e `MINORS_MINIMUM_AGE` decidido.
5. Alertas "Denúncia envolvendo menor sem resposta" e "Imagens e vídeos de menores esperando revisão" chegando no e-mail de quem modera.
6. Primeiro relatório de transparência marcado na agenda.
