import type { Angle, DepthLevel, LabType, QuestType, Relation, ReportReason, ReportTarget } from "./types";

export const REPORT_REASONS: Record<ReportReason, { name: string; hint: string }> = {
  spam: { name: "Spam ou propaganda", hint: "Links de venda, repetição, conteúdo fora do assunto" },
  harassment: { name: "Ataque ou assédio", hint: "Ofensas, ameaças ou perseguição a alguém" },
  misinformation: { name: "Informação falsa", hint: "Afirma como fato algo que as fontes desmentem" },
  sexual_content: { name: "Conteúdo sexual", hint: "Nudez ou conteúdo sexual explícito" },
  minor_safety: { name: "Risco a menores", hint: "Qualquer coisa que coloque crianças ou adolescentes em risco" },
  other: { name: "Outro motivo", hint: "Conte nos detalhes o que aconteceu" },
};

export const REPORT_TARGETS: Record<ReportTarget, string> = {
  user: "Pessoa",
  quest: "Quest",
  contribution: "Resposta",
  lab: "Laboratório",
};

export const MODERATION_ACTIONS: Record<string, string> = {
  hide_content: "Escondeu",
  restore_content: "Restaurou",
  suspend_user: "Suspendeu",
  unsuspend_user: "Reativou",
  warn_user: "Avisou",
  end_lab: "Encerrou",
  dismiss_report: "Descartou as denúncias",
  auto_hide: "Escondido automaticamente",
  kick_from_lab: "Removeu do laboratório",
  revert_lab: "Voltou a conversa do laboratório",
  remove_image: "Removeu a imagem",
  remove_video: "Removeu o vídeo",
  change_role: "Mudou o papel na equipe",
  pick_daily: "Escolheu a Pergunta do dia",
  approve_media: "Aprovou uma mídia de adolescente",
  reject_media: "Recusou uma mídia",
  block_file: "Bloqueou um arquivo",
};

export const LAB_TYPES: Record<LabType, { name: string; hint: string }> = {
  explore: { name: "Explorar", hint: "Puxar o fio de uma ideia em grupo" },
  debate: { name: "Debater", hint: "Duas visões sobre a quest, com público" },
  build: { name: "Construir", hint: "Montar uma explicação juntos" },
  solve: { name: "Resolver", hint: "Atacar um problema passo a passo" },
};

export const LEVELS: Record<DepthLevel, { name: string; to: string; in: string; description: string; sourceRequired: boolean }> = {
  surface: { name: "Superfície", to: "à Superfície", in: "na Superfície", description: "Para qualquer pessoa, com analogias.", sourceRequired: false },
  orbit: { name: "Órbita", to: "à Órbita", in: "na Órbita", description: "Os conceitos corretos, sem exigir formação.", sourceRequired: false },
  deep_dive: { name: "Mergulho", to: "ao Mergulho", in: "no Mergulho", description: "Para quem estuda a área. Pede fontes.", sourceRequired: true },
  abyss: { name: "Abismo", to: "ao Abismo", in: "no Abismo", description: "Para especialistas. Pede fontes.", sourceRequired: true },
};

export const TYPES: Record<QuestType, { name: string; example: string }> = {
  how_why: { name: "Como e por quê", example: "Como a matéria surge do nada?" },
  paradox: { name: "Paradoxo", example: "Como 0 pode ser nada, se nada não existe?" },
  what_if: { name: "E se...?", example: "E se a gravidade dobrasse amanhã?" },
  counterfactual: { name: "Contrafactual", example: "E se Einstein não tivesse existido?" },
  what_breaks: { name: "O que quebraria", example: "E se a luz andasse a 100 km/h?" },
  steelman: { name: "Defenda a teoria errada", example: "Qual é o melhor argumento a favor do éter?" },
  frontier: { name: "Fronteira", example: "Por que existe mais matéria que antimatéria?" },
};

export const RELATION_NAMES: Record<Relation, { name: string; incoming: string; hint: string }> = {
  leads_to: { name: "Leva a", incoming: "Vem de", hint: "Uma pergunta que esta faz surgir" },
  related: { name: "Relacionada", incoming: "Relacionada", hint: "O mesmo assunto visto de outro lado" },
  prerequisite: { name: "Antes, entenda", incoming: "Ajuda a entender", hint: "Uma pergunta que ajuda a entender esta" },
};

export const ANGLE_NAMES: Record<Angle, string> = {
  physics: "Física",
  math: "Matemática",
  philosophy: "Filosofia",
  history: "História",
  analogy: "Analogia",
  simulation: "Simulação",
  other: "Outro ângulo",
};
