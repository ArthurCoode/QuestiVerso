import { expect, test } from "@playwright/test";
import { answer, chooseAreas, chooseType, createQuest, expectNoSidewaysScroll, newAccount, pngOf, register } from "./helpers";

test("people edit their profile over it and see their quests and answers", async ({ page }) => {
  const account = newAccount("Ana");
  await register(page, account);
  const title = `Por que o céu é azul ${account.username}?`;
  await createQuest(page, title);
  await answer(page, "Porque a luz azul se espalha mais.");

  await page.getByRole("link", { name: "Perfil" }).click();
  await expect(page).toHaveURL(`/u/${account.username}`);
  const stats = page.getByRole("list", { name: "Números do perfil" });
  await expect(stats).toContainText("1 quest");
  await expect(stats).toContainText("1 resposta");
  await expect(page.locator("article[data-quest]").getByRole("link", { name: title })).toBeVisible();

  await page.getByRole("button", { name: "Editar perfil" }).click();
  const editor = page.getByRole("dialog", { name: "Editar perfil" });
  await expect(editor.getByText(`@${account.username}`)).toBeVisible();
  await editor.getByLabel("Nome de exibição").fill("Ana Lúcia");
  await editor.getByLabel("Bio").fill("Curiosa sobre o céu.");
  await expect(page.locator("h1")).toHaveText("Ana Lúcia");
  await editor.getByRole("button", { name: "Cancelar" }).click();
  await expect(editor).toBeHidden();
  await expect(page.locator("h1")).toHaveText("Ana");

  await page.getByRole("button", { name: "Editar perfil" }).click();
  await editor.getByLabel("Nome de exibição").fill("Ana Lúcia");
  await editor.getByLabel("Bio").fill("Curiosa sobre o céu.");
  await editor.locator("input[type=file]").setInputFiles({ name: "foto.png", mimeType: "image/png", buffer: pngOf(900, 600) });
  await expect(editor.getByText("Trocar foto")).toBeVisible();
  await editor.getByRole("button", { name: "Salvar" }).click();
  await expect(editor).toBeHidden();
  await expect(page.getByText("Perfil atualizado.")).toBeVisible();
  await page.reload();
  await expect(page.getByRole("heading", { level: 1, name: "Ana Lúcia" })).toBeVisible();
  await expect(page.getByText("Curiosa sobre o céu.")).toBeVisible();
  const photo = page.locator("main header img").first();
  await expect(photo).toHaveAttribute("src", /\/api\/media\//);
  expect(await photo.evaluate((image: HTMLImageElement) => [image.naturalWidth, image.naturalHeight])).toEqual([512, 512]);

  await page.getByRole("navigation", { name: "Conteúdo do perfil" }).getByRole("link", { name: "Respostas" }).click();
  const answers = page.getByRole("list", { name: "Respostas" });
  await expect(answers).toContainText("Porque a luz azul se espalha mais.");
  await answers.getByRole("link").first().click();
  await expect(page).toHaveURL(/\/quest\/[^?]+$/);
  await expect(page.getByRole("region", { name: "Superfície" })).toContainText("Porque a luz azul se espalha mais.");

  await page.goto("/conta");
  await expect(page).toHaveURL("/configuracoes");
  await page.getByRole("link", { name: /Editar perfil/ }).click();
  await expect(page.getByRole("dialog", { name: "Editar perfil" })).toBeVisible();
});

test("a quest carries an image without its hidden data", async ({ page, browser }) => {
  const account = newAccount("Ana");
  await register(page, account);
  const title = `O que tem nesta foto ${account.username}?`;
  await page.goto("/nova");
  await page.getByLabel("Pergunta", { exact: true }).fill(title);
  await page.getByLabel("Adicionar imagem").setInputFiles({ name: "foto.png", mimeType: "image/png", buffer: pngOf(2400, 1800) });
  await page.getByLabel(/Descreva a imagem/).fill("Um degradê colorido");
  await expect(page.getByRole("img", { name: "Um degradê colorido" })).toBeVisible();
  await page.getByRole("button", { name: "Tirar imagem" }).click();
  await expect(page.getByRole("img", { name: "Um degradê colorido" })).toHaveCount(0);
  await expect(page.getByLabel(/Descreva a imagem/)).toHaveCount(0);
  await page.getByLabel("Adicionar imagem").setInputFiles({ name: "texto.txt", mimeType: "text/plain", buffer: Buffer.from("oi") });
  await expect(page.getByRole("alert").filter({ hasText: "Escolha um arquivo de imagem." })).toBeVisible();
  await page.getByLabel("Adicionar imagem").setInputFiles({ name: "foto.png", mimeType: "image/png", buffer: pngOf(2400, 1800) });
  await expect(page.getByLabel(/Descreva a imagem/)).toHaveValue("");
  await page.getByLabel(/Descreva a imagem/).fill("  Um degradê do verde ao laranja  ");
  await expect(page.getByRole("img", { name: "Um degradê do verde ao laranja" })).toBeVisible();
  await chooseType(page, "Paradoxo");
  await chooseAreas(page, "Tempo");
  await page.getByRole("button", { name: "Publicar", exact: true }).click();
  await expect(page.getByRole("heading", { level: 1, name: title })).toBeVisible();

  const image = page.locator("article[data-quest] img").first();
  await expect(image).toHaveAttribute("alt", "Um degradê do verde ao laranja");
  const src = await image.getAttribute("src");
  expect(src).toMatch(/^\/api\/media\//);
  const visitor = await browser.newPage();
  const response = await visitor.request.get(src!);
  expect(response.headers()["content-type"]).toBe("image/jpeg");
  const bytes = await response.body();
  expect(bytes.subarray(0, 2).toString("hex")).toBe("ffd8");
  await visitor.goto(`/u/${account.username}`);
  await expect(visitor.locator("article[data-quest][data-media]").filter({ hasText: title })).toBeVisible();
  await visitor.close();
});

test("people follow someone and see what they do in the following feed", async ({ page, browser }) => {
  const author = newAccount("Bia");
  const authorPage = await browser.newPage();
  await register(authorPage, author);
  const title = `O que existia antes do Big Bang ${author.username}?`;
  await createQuest(authorPage, title);

  await register(page, newAccount("Caio"));
  await page.goto("/seguindo");
  await expect(page.getByRole("heading", { name: "Nada por aqui ainda" })).toBeVisible();

  await page.goto(`/u/${author.username}`);
  await page.getByRole("button", { name: "Seguir Bia" }).click();
  await expect(page.getByRole("button", { name: "Seguindo Bia" })).toHaveAttribute("aria-pressed", "true");
  await expect(page.getByRole("list", { name: "Números do perfil" })).toContainText("1 seguidor");

  await page.goto("/");
  await page.getByRole("navigation", { name: "Feeds" }).getByRole("link", { name: "Seguindo" }).click();
  await expect(page).toHaveURL("/seguindo");
  const post = page.locator("article[data-quest]").first();
  await expect(post.getByRole("heading", { name: title })).toBeVisible();
  await expect(post.getByText("Bia criou esta quest")).toBeVisible();

  await authorPage.close();

  await post.getByRole("link", { name: /^Bia/ }).first().click();
  await expect(page).toHaveURL(`/u/${author.username}`);
  await page.getByRole("link", { name: /seguidor/ }).click();
  await expect(page.getByRole("heading", { name: "Seguidores" })).toBeVisible();
  await expect(page.getByRole("link", { name: /Caio/ })).toBeVisible();

  await page.goto(`/u/${author.username}`);
  await page.getByRole("button", { name: "Seguindo Bia" }).click();
  await expect(page.getByRole("button", { name: "Seguir Bia" })).toBeVisible();
  await page.goto("/seguindo");
  await expect(page.getByRole("heading", { name: "Nada por aqui ainda" })).toBeVisible();
});

test("visitors see profiles and are asked to log in to follow", async ({ page, browser }) => {
  const author = newAccount("Duda");
  await register(page, author);

  const visitor = await browser.newPage();
  await visitor.goto(`/u/${author.username}`);
  await expect(visitor.getByRole("heading", { level: 1, name: "Duda" })).toBeVisible();
  await expect(visitor.getByText("Nenhuma quest por aqui ainda.")).toBeVisible();
  await visitor.getByRole("link", { name: "Seguir" }).click();
  await expect(visitor).toHaveURL(/\/entrar\?voltar=/);
  await visitor.goto("/seguindo");
  await expect(visitor).toHaveURL(/\/entrar\?voltar=%2Fseguindo/);

  const response = await visitor.goto("/u/ninguem_existe_aqui");
  expect(response?.status()).toBe(404);
  await visitor.close();
});

test("explore finds people by name or @ and follows them from the results", async ({ page, browser }) => {
  const bia = newAccount("Bia Estrela");
  const biaPage = await browser.newPage();
  await register(biaPage, bia);
  await biaPage.close();

  await register(page, newAccount("Caio"));
  await page.goto("/explorar");
  const search = page.getByRole("searchbox", { name: "Buscar quests e pessoas" });
  await search.fill(`@${bia.username}`);
  const results = page.getByRole("region", { name: "Pessoas encontradas" });
  await expect(results.getByRole("link", { name: new RegExp(`@${bia.username}`) })).toBeVisible();
  await expect(page.getByRole("navigation", { name: "Áreas" })).toHaveCount(0);
  await expect(page).toHaveURL(new RegExp(`busca=%40${bia.username}`));

  await results.getByRole("button", { name: "Seguir Bia Estrela" }).click();
  await expect(results.getByRole("button", { name: "Seguindo Bia Estrela" })).toHaveAttribute("aria-pressed", "true");

  await search.fill("ninguem com este nome xyz");
  await expect(page.getByText(/Nada encontrado para/)).toBeVisible();
  await page.getByRole("button", { name: "Limpar busca" }).click();
  await expect(page.getByRole("navigation", { name: "Áreas" })).toBeVisible();
  await expect(page).toHaveURL("/explorar");

  await page.goto(`/explorar?busca=${bia.username}`);
  await expect(search).toHaveValue(bia.username);
  await results.getByRole("link", { name: new RegExp(`@${bia.username}`) }).click();
  await expect(page).toHaveURL(`/u/${bia.username}`);
  await expectNoSidewaysScroll(page);
});
