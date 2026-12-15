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

export type Reaction ={ thinkCount: number; reactedByMe: boolean };
