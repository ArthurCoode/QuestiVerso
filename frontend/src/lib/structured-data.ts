import { bestOf } from "./card";
import { plainText } from "./plain-text";
import { absolute, SITE_DESCRIPTION, SITE_NAME } from "./site";
import type { Author, Deck, Profile } from "./types";
import { LEVELS, TYPES } from "./vocabulary";

const ORGANIZATION_ID = absolute("/#organizacao");
const WEBSITE_ID = absolute("/#site");

function person(author: Author) {
  return {
    "@type": "Person",
    name: author.displayName,
    alternateName: `@${author.username}`,
    url: absolute(`/u/${author.username}`),
    ...(author.avatar ? { image: absolute(author.avatar) } : {}),
  };
}

export function siteGraph() {
  return {
    "@context": "https://schema.org",
    "@graph": [
      {
        "@type": "Organization",
        "@id": ORGANIZATION_ID,
        name: SITE_NAME,
        url: absolute("/"),
        logo: { "@type": "ImageObject", url: absolute("/icons/icon-512.png"), width: 512, height: 512 },
      },
      {
        "@type": "WebSite",
        "@id": WEBSITE_ID,
        name: SITE_NAME,
        description: SITE_DESCRIPTION,
        url: absolute("/"),
        inLanguage: "pt-BR",
        publisher: { "@id": ORGANIZATION_ID },
        potentialAction: {
          "@type": "SearchAction",
          target: { "@type": "EntryPoint", urlTemplate: absolute("/explorar?busca={search_term_string}") },
          "query-input": "required name=search_term_string",
        },
      },
    ],
  };
}

export function questGraph({ quest, top }: Deck) {
  const url = absolute(`/quest/${quest.id}`);
  const total = Object.values(quest.contributionCounts).reduce((sum, count) => sum + count, 0);
  const best = bestOf(top);
  const area = quest.areas[0];
  const text = [quest.title, quest.context ? plainText(quest.context) : null].filter(Boolean).join(" ");
  return {
    "@context": "https://schema.org",
    "@graph": [
      {
        "@type": "QAPage",
        "@id": `${url}#pagina`,
        url,
        name: quest.title,
        inLanguage: "pt-BR",
        isPartOf: { "@id": WEBSITE_ID },
        ...(quest.image ? { primaryImageOfPage: { "@type": "ImageObject", url: absolute(quest.image), ...(quest.imageAlt ? { caption: quest.imageAlt } : {}) } } : {}),
        mainEntity: {
          "@type": "Question",
          name: quest.title,
          text,
          answerCount: total,
          dateCreated: quest.createdAt,
          ...(quest.editedAt ? { dateModified: quest.editedAt } : {}),
          author: person(quest.author),
          about: quest.areas.map((item) => ({ "@type": "Thing", name: item.name })),
          genre: TYPES[quest.type].name,
          ...(best
            ? {
                suggestedAnswer: [
                  {
                    "@type": "Answer",
                    text: plainText(best.body),
                    dateCreated: best.createdAt,
                    upvoteCount: best.thinkCount,
                    url: `${url}#resposta-${best.id}`,
                    author: person(best.author),
                    educationalLevel: LEVELS[best.depthLevel].name,
                  },
                ],
              }
            : {}),
        },
      },
      {
        "@type": "BreadcrumbList",
        itemListElement: [
          { "@type": "ListItem", position: 1, name: "Início", item: absolute("/") },
          ...(area ? [{ "@type": "ListItem", position: 2, name: area.name, item: absolute(`/explorar?area=${area.slug}`) }] : []),
          { "@type": "ListItem", position: area ? 3 : 2, name: quest.title, item: url },
        ],
      },
    ],
  };
}

export function profileGraph(profile: Profile) {
  const url = absolute(`/u/${profile.username}`);
  return {
    "@context": "https://schema.org",
    "@type": "ProfilePage",
    url,
    inLanguage: "pt-BR",
    isPartOf: { "@id": WEBSITE_ID },
    mainEntity: {
      ...person(profile),
      identifier: profile.id,
      ...(profile.bio ? { description: profile.bio } : {}),
      interactionStatistic: [
        { "@type": "InteractionCounter", interactionType: "https://schema.org/FollowAction", userInteractionCount: profile.counts.followers },
      ],
      agentInteractionStatistic: [
        { "@type": "InteractionCounter", interactionType: "https://schema.org/WriteAction", userInteractionCount: profile.counts.quests + profile.counts.answers },
      ],
    },
  };
}
