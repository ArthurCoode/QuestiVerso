export type Inline = { kind: "text" | "formula"; value: string };
export type Block = { kind: "paragraph"; content: Inline[] } | { kind: "formula"; value: string };

const DISPLAY_FORMULA = /\$\$([^$]+)\$\$/g;
const INLINE_FORMULA = /\$(?!\s)([^$\n]*[^$\s])\$(?!\d)/g;

export function parseRichText(text: string): Block[] {
  const blocks: Block[] = [];
  let position = 0;
  for (const match of text.matchAll(DISPLAY_FORMULA)) {
    blocks.push(...parseParagraphs(text.slice(position, match.index)));
    blocks.push({ kind: "formula", value: (match[1] ?? "").trim() });
    position = match.index + match[0].length;
  }
  return [...blocks, ...parseParagraphs(text.slice(position))];
}

function parseParagraphs(text: string): Block[] {
  return text
    .split(/\r?\n[^\S\n]*\r?\n/)
    .map((paragraph) => paragraph.trim())
    .filter((paragraph) => paragraph !== "")
    .map((paragraph) => ({ kind: "paragraph", content: parseInline(paragraph) }));
}

function parseInline(text: string): Inline[] {
  const content: Inline[] = [];
  let position = 0;
  for (const match of text.matchAll(INLINE_FORMULA)) {
    if (match.index > position) {
      content.push({ kind: "text", value: text.slice(position, match.index) });
    }
    content.push({ kind: "formula", value: match[1] ?? "" });
    position = match.index + match[0].length;
  }
  if (position < text.length) {
    content.push({ kind: "text", value: text.slice(position) });
  }
  return content;
}
