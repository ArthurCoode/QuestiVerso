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

export type Author = { id: string; username: string; displayName: string };

export type CurrentUser = Author & { email: string };

export type QuestSummary = {
  id: string;
  title: string;
  type: QuestType;
  areas: Area[];
  author: Author;
  createdAt: string;
  editedAt: string | null;
};

export type Quest = QuestSummary & {
  context: string | null;
  contributionCounts: Record<DepthLevel, number>;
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
};

export type Person = Author & { bio: string | null; followedByMe: boolean };

export type AuthoredAnswer = { contribution: Contribution; quest: QuestRef };

export type Follow = { followers: number; followedByMe: boolean };

export const LAB_TYPE_VALUES = ["explore", "debate", "build", "solve"] as const;

export type LabType = (typeof LAB_TYPE_VALUES)[number];

export type Lab = {
  id: string;
  quest: QuestRef;
  host: Author;
  type: LabType;
  title: string | null;
  status: "scheduled" | "live" | "ended";
  startedAt: string | null;
  endedAt: string | null;
  forkedFrom: { id: string; seq: number } | null;
  eventCount: number;
  people: Author[];
};
