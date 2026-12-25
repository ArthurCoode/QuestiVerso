export const DEPTH_LEVELS = ["surface", "orbit", "deep_dive", "abyss"] as const;
export type DepthLevel = (typeof DEPTH_LEVELS)[number];

export const QUEST_TYPES = [
  "how_why",
  "paradox",
  "what_if",
  "counterfactual",
  "what_breaks",
  "steelman",
  "frontier",
] as const;
export type QuestType = (typeof QUEST_TYPES)[number];

export const ANGLES = ["physics", "math", "philosophy", "history", "analogy", "simulation", "other"] as const;
export type Angle = (typeof ANGLES)[number];

export type Area = { slug: string; name: string };

export type Author = { id: string; username: string; displayName: string; avatar?: string | null };

export type Role = "user" | "moderator" | "admin";

export type CurrentUser = Author & {
  email: string;
  role: Role;
  termsAccepted: boolean;
  emailVerified: boolean;
  privateProfile: boolean;
  guardianPending: boolean;
  minor: boolean;
  guardian: boolean;
  ageVerified: boolean;
};

export type Video = {
  id: string;
  status: "uploading" | "processing" | "ready" | "failed";
  error: string | null;
  src: string | null;
  poster: string | null;
  captions: string | null;
  durationMs: number | null;
  width: number | null;
  height: number | null;
  reviewing: boolean;
};

export type VideoConfig = { enabled: boolean; maxBytes: number; maxSeconds: number; types: string[] };

export function withoutReviewedMedia<T extends { image: string | null; imageReviewing: boolean }>(quest: T): T {
  return quest.imageReviewing ? { ...quest, image: null } : quest;
}

export function canModerate(user: { role: Role } | null): boolean {
  return user?.role === "moderator" || user?.role === "admin";
}

export type QuestSummary = {
  id: string;
  title: string;
  image: string | null;
  imageAlt: string | null;
  imageReviewing: boolean;
  video: Video | null;
  type: QuestType;
  areas: Area[];
  author: Author;
  contributionCounts: Record<DepthLevel, number>;
  createdAt: string;
  editedAt: string | null;
};

export type Quest = QuestSummary & {
  context: string | null;
};

export type Contribution = {
  id: string;
  depthLevel: DepthLevel;
  angle: Angle;
  body: string;
  sources: { url: string; title: string | null }[];
  author: Author;
  thinkCount: number;
  reactedByMe: boolean;
  createdAt: string;
  editedAt: string | null;
};

export type Page<T> = { items: T[]; nextCursor: string | null };

export type Deck = { quest: Quest; top: Record<DepthLevel, Contribution | null> };

export const RELATIONS = ["leads_to", "related", "prerequisite"] as const;
export type Relation = (typeof RELATIONS)[number];

export type QuestRef = { id: string; title: string; type: QuestType };

export type QuestLink = { quest: QuestRef; relation: Relation; createdBy: Author; createdAt: string; removable: boolean };

export type Links = { outgoing: QuestLink[]; incoming: QuestLink[] };

export type QuestMap = {
  nodes: (QuestRef & { distance: number })[];
  edges: { from: string; to: string; relation: Relation }[];
};

export type Reaction ={ thinkCount: number; reactedByMe: boolean };

export type FeedTab = "for_you" | "following";

export type Reason = { kind: "created" | "answered"; actor: Author; level: DepthLevel | null };

export type FeedItem = Deck & { reason: Reason | null };

export type FeedPage = { items: FeedItem[]; nextCursor: string | null };

export type Profile = Author & {
  bio: string | null;
  counts: { quests: number; answers: number; followers: number; following: number };
  followedByMe: boolean;
  blockedByMe: boolean;
  privateProfile: boolean;
  requestedByMe: boolean;
  contentVisible: boolean;
  pendingRequests: number | null;
};

export type Person = Author & { bio: string | null; followedByMe: boolean };

export type AuthoredAnswer = { contribution: Contribution; quest: QuestRef };

export type Follow = { followers: number; followedByMe: boolean; requestedByMe: boolean };

export const LAB_TYPE_VALUES = ["explore", "debate", "build", "solve"] as const;

export type LabType = (typeof LAB_TYPE_VALUES)[number];

export type Lab = {
  id: string;
  quest: QuestRef;
  host: Author;
  type: LabType;
  title: string | null;
  status: "scheduled" | "live" | "ended" | "canceled";
  scheduledFor: string | null;
  startedAt: string | null;
  endedAt: string | null;
  forkedFrom: { id: string; seq: number } | null;
  eventCount: number;
  reminders: number;
  reminded: boolean;
  people: Author[];
  format: "chat" | "board";
};

export const REPORT_REASON_VALUES = ["spam", "harassment", "misinformation", "sexual_content", "minor_safety", "other"] as const;

export type ReportReason = (typeof REPORT_REASON_VALUES)[number];

export type ReportTarget = "user" | "quest" | "contribution" | "lab";

export type ReportSubject = { type: ReportTarget; id: string; label: string };

export type ModerationAction =
  | "hide_content"
  | "restore_content"
  | "suspend_user"
  | "unsuspend_user"
  | "warn_user"
  | "end_lab"
  | "dismiss_report"
  | "remove_image"
  | "remove_video";

export type QueueItem = {
  targetType: ReportTarget;
  targetId: string;
  priority: boolean;
  preview: {
    title: string;
    text: string | null;
    author: Author;
    link: string;
    hidden: boolean;
    suspendedUntil: string | null;
    image: string | null;
    imageAlt: string | null;
    video: string | null;
  };
  reports: number;
  reasons: Partial<Record<ReportReason, number>>;
  latest: { reason: ReportReason; details: string | null; reporter: string; at: string }[];
  firstAt: string;
  lastAt: string;
};

export type TeamMember = { person: Author; role: Role };

export type SiteSetting = { key: string; label: string; enabled: boolean; changedAt: string | null; changedBy: Author | null };

export type RitualQuest = { id: string; title: string; type: QuestType; author: Author; answers: number; thinks: number };

export type DailyQuestion = { day: string; quest: RitualQuest; chosen: boolean };

export type WeeklyAnswer = {
  week: string;
  contributionId: string;
  excerpt: string;
  depthLevel: DepthLevel;
  angle: Angle;
  author: Author;
  questId: string;
  questTitle: string;
  reactions: number;
};

export type Rituals = { daily: DailyQuestion | null; weekly: WeeklyAnswer | null };

export type PlannedDay = { day: string; quest: RitualQuest | null; chosen: boolean };

export const NOTIFICATION_TYPES = ["new_contribution", "reaction", "new_follower", "new_link", "lab_scheduled", "lab_starting", "moderation", "weekly_answer", "follow_request", "follow_accepted", "guardian"] as const;
export type NotificationType = (typeof NOTIFICATION_TYPES)[number];

export const MUTABLE_NOTIFICATIONS = ["new_contribution", "reaction", "new_follower", "new_link", "lab_scheduled", "lab_starting", "follow_request"] as const;
export type MutableNotification = (typeof MUTABLE_NOTIFICATIONS)[number];

export type AppNotification = {
  id: string;
  type: NotificationType;
  actor: Author | null;
  count: number;
  detail: string | null;
  targetType: ReportTarget | null;
  questTitle: string | null;
  excerpt: string | null;
  link: string | null;
  read: boolean;
  createdAt: string;
};

export type NotificationPage = { items: AppNotification[]; nextCursor: string | null; unread: number };

export type ModerationEntry = {
  id: string;
  action: string;
  targetType: ReportTarget;
  targetId: string;
  moderator: string | null;
  note: string | null;
  at: string;
};
