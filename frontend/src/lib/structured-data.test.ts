import { describe, expect, it } from "vitest";
import { jsonLd } from "./site";
import { profileGraph, questGraph, siteGraph } from "./structured-data";
import type { Contribution, Deck } from "./types";

const ana = { id: "a", username: "ana", displayName: "Ana", avatar: "/api/media/foto" };

const best: Contribution = {
  id: "c1",
  depthLevel: "surface",
  angle: "analogy",
  body: "O zero é um *nome* para a ausência, como $0$.",
  sources: [],
  author: ana,
  thinkCount: 7,
  reactedByMe: false,
  createdAt: "2026-12-02T00:00:00Z",
  editedAt: null,
};

const deck: Deck = {
  quest: {
    id: "q1",
    title: "Como 0 pode ser nada?",
    image: "/api/media/img",
    imageAlt: "Um zero desenhado no quadro",
    imageReviewing: false,
    video: null,
    type: "paradox",
    areas: [{ slug: "matematica", name: "Matemática" }],
    author: ana,
    createdAt: "2026-12-01T00:00:00Z",
    editedAt: null,
    context: "Se nada **não existe**...",
    contributionCounts: { surface: 2, orbit: 1, deep_dive: 0, abyss: 0 },
  },
  top: { surface: best, orbit: null, deep_dive: null, abyss: null },
};

describe("questGraph", () => {
  it("describes the quest as a question page with its best visible answer", () => {
    expect(questGraph(deck)).toMatchObject({
      "@graph": [
        {
          "@type": "QAPage",
          url: "https://questi-verso.vercel.app/quest/q1",
          primaryImageOfPage: { "@type": "ImageObject", url: "https://questi-verso.vercel.app/api/media/img", caption: "Um zero desenhado no quadro" },
          mainEntity: {
            "@type": "Question",
            name: "Como 0 pode ser nada?",
            text: "Como 0 pode ser nada? Se nada não existe...",
            answerCount: 3,
            suggestedAnswer: [
              {
                text: "O zero é um nome para a ausência, como 0.",
                upvoteCount: 7,
                url: "https://questi-verso.vercel.app/quest/q1#resposta-c1",
                author: { name: "Ana", url: "https://questi-verso.vercel.app/u/ana" },
              },
            ],
          },
        },
        {
          "@type": "BreadcrumbList",
          itemListElement: [{ name: "Início" }, { name: "Matemática" }, { name: "Como 0 pode ser nada?", position: 3 }],
        },
      ],
    });
  });
});

describe("profileGraph", () => {
  it("describes a person with followers and what they wrote", () => {
    const profile = { ...ana, bio: "Curiosa.", counts: { quests: 2, answers: 3, followers: 4, following: 1 }, followedByMe: false, blockedByMe: false, privateProfile: false, requestedByMe: false, contentVisible: true, pendingRequests: null };
    expect(profileGraph(profile)).toMatchObject({
      "@type": "ProfilePage",
      mainEntity: {
        name: "Ana",
        alternateName: "@ana",
        description: "Curiosa.",
        image: "https://questi-verso.vercel.app/api/media/foto",
        interactionStatistic: [{ userInteractionCount: 4 }],
        agentInteractionStatistic: [{ userInteractionCount: 5 }],
      },
    });
  });
});

describe("jsonLd", () => {
  it("cannot close the script tag it lives in", () => {
    const text = jsonLd({ name: "</script><script>alert(1)</script>" });
    expect(text).not.toContain("</script>");
    expect(JSON.parse(text)).toEqual({ name: "</script><script>alert(1)</script>" });
  });

  it("offers a site search action", () => {
    expect(JSON.stringify(siteGraph())).toContain("/explorar?busca={search_term_string}");
  });
});
