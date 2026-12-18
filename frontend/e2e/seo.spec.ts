import { expect, test, type Page } from "@playwright/test";
import { answer, createQuest, newAccount, register } from "./helpers";

const SITE = "https://questi-verso.vercel.app";

function meta(page: Page, selector: string) {
  return page.locator(selector).first().getAttribute("content");
}

async function graph(page: Page): Promise<string> {
  const scripts = await page.locator("script[type='application/ld+json']").allTextContents();
  return scripts.join("\n");
}

test("search engines find the robots rules, the sitemap and the app manifest", async ({ request }) => {
  const robots = await (await request.get("/robots.txt")).text();
  expect(robots).toContain("Disallow: /nova");
  expect(robots).toContain("Disallow: /quest/*/editar");
  expect(robots).toContain(`Sitemap: ${SITE}/sitemap.xml`);

  const sitemap = await request.get("/sitemap.xml");
  expect(sitemap.ok()).toBe(true);
  const xml = await sitemap.text();
  expect(xml).toContain(`<loc>${SITE}/explorar</loc>`);
  expect(xml).toContain(`<loc>${SITE}/explorar?area=tempo</loc>`.replace("&", "&amp;"));

  const manifest = await (await request.get("/manifest.webmanifest")).json();
  expect(manifest).toMatchObject({ short_name: "QuestiVerso", lang: "pt-BR", display: "standalone", start_url: "/" });
  expect((await request.get(manifest.icons[1].src)).headers()["content-type"]).toBe("image/png");
});

test("a quest page tells search engines and social networks what it is about", async ({ page, browser, request }, info) => {
  const account = newAccount("Busca");
  await register(page, account);
  const quest = await createQuest(page, "Por que o gelo flutua na água?", "Quase tudo afunda quando congela.");
  await answer(page, "Porque ao congelar a água forma cristais com espaços vazios e fica menos densa.");

  const visitor = await (await browser.newContext({ ...info.project.use })).newPage();
  await visitor.goto(`${quest}?nivel=superficie`);
  await expect(visitor).toHaveTitle("Por que o gelo flutua na água? · 1 resposta | QuestiVerso");
  expect(await meta(visitor, "meta[name=description]")).toBe(`${account.name}, na Superfície: Porque ao congelar a água forma cristais com espaços vazios e fica menos densa.`);
  await expect(visitor.locator("link[rel=canonical]")).toHaveAttribute("href", `${SITE}${quest}`);
  expect(await meta(visitor, "meta[property='og:type']")).toBe("article");
  expect(await meta(visitor, "meta[name='twitter:card']")).toBe("summary_large_image");
  const image = await meta(visitor, "meta[property='og:image']");
  expect(image).toContain(`${SITE}${quest}/opengraph-image`);

  const ld = await graph(visitor);
  expect(ld).toContain('"@type":"QAPage"');
  expect(ld).toContain('"@type":"Answer"');
  expect(ld).toContain('"@type":"BreadcrumbList"');
  expect(ld).toContain('"urlTemplate":"https://questi-verso.vercel.app/explorar?busca={search_term_string}"');
  await expect(visitor.locator(`#resposta-${JSON.parse(ld.split("\n").find((text) => text.includes("QAPage"))!)["@graph"][0].mainEntity.suggestedAnswer[0].url.split("#resposta-")[1]}`)).toHaveCount(1);

  const card = await request.get(new URL(image!).pathname + new URL(image!).search);
  expect(card.headers()["content-type"]).toBe("image/png");
  expect((await card.body()).byteLength).toBeGreaterThan(10_000);
});

test("a profile page describes the person and links its share image", async ({ page, browser, request }, info) => {
  const account = newAccount("Retrato");
  await register(page, account);
  await createQuest(page, "O que existe antes do Big Bang?");

  const visitor = await (await browser.newContext({ ...info.project.use })).newPage();
  await visitor.goto(`/u/${account.username}`);
  await expect(visitor).toHaveTitle(`${account.name} (@${account.username}) | QuestiVerso`);
  expect(await meta(visitor, "meta[name=description]")).toBe(`${account.name}: 1 quest, 0 respostas e 0 seguidores no QuestiVerso.`);
  await expect(visitor.locator("link[rel=canonical]")).toHaveAttribute("href", `${SITE}/u/${account.username}`);
  expect(await graph(visitor)).toContain('"@type":"ProfilePage"');
  await expect(visitor.locator("meta[name=robots][content*=noindex]")).toHaveCount(0);

  const image = new URL((await meta(visitor, "meta[property='og:image']"))!);
  expect((await request.get(image.pathname + image.search)).headers()["content-type"]).toBe("image/png");
});

test("pages that only make sense signed in stay out of search results", async ({ page, request }) => {
  await register(page, newAccount("Privada"));
  for (const path of ["/nova", "/seguindo"]) {
    await page.goto(path);
    expect(await page.locator("meta[name=robots]").getAttribute("content")).toContain("noindex");
  }
  await page.goto("/explorar?area=universo");
  await expect(page).toHaveTitle("Perguntas sobre Universo | QuestiVerso");
  await expect(page.locator("link[rel=canonical]")).toHaveAttribute("href", `${SITE}/explorar?area=universo`);
  await expect(page.locator("meta[property='og:image']")).toHaveAttribute("content", `${SITE}/opengraph-image`);
  expect((await request.get("/opengraph-image")).headers()["content-type"]).toBe("image/png");
});
