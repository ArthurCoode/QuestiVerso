import { expect, test } from "@playwright/test";
import { answer, answersSheet, createQuest, expectNoSidewaysScroll, logIn, newAccount, register, seedQuests } from "./helpers";

test("a visitor is sent to log in and comes back to where they were", async ({ page }) => {
  await page.goto("/");
  await page.getByRole("navigation", { name: "Principal" }).getByRole("link", { name: "Criar quest" }).click();
  await expect(page).toHaveURL(/\/entrar\?voltar=%2Fnova/);

  const account = newAccount("Ana");
  await page.getByRole("link", { name: "Crie a sua" }).click();
  await register(page, account, "/nova");
  await expect(page).toHaveURL(/\/nova$/);

  await page.getByRole("link", { name: "Conta" }).click();
  await expect(page.getByText(`@${account.username}`)).toBeVisible();
  await page.getByRole("button", { name: "Sair", exact: true }).click();
  await expect(page.getByRole("link", { name: "Entrar", exact: true })).toBeVisible();

  await page.goto("/entrar?voltar=%2Fnova");
  await logIn(page, account, "senha errada");
  await expect(page.getByText("E-mail ou senha inválidos")).toBeVisible();
  await expect(page.getByLabel("E-mail")).toHaveValue(account.email);

  await logIn(page, account);
  await expect(page).toHaveURL(/\/nova$/);
});

test("login never sends people to another site", async ({ page }) => {
  await register(page, newAccount("Ana"), "//example.org/roubo");
  await expect(page).toHaveURL("/");
});

test("the registration form points to the first field to fix", async ({ page }) => {
  await page.goto("/cadastro");
  await page.getByLabel("Data de nascimento").fill("2020-01-01");
  await page.getByLabel("Username").fill("com espaço");
  await page.getByRole("button", { name: "Criar conta" }).click();

  await expect(page.getByLabel("Nome de exibição")).toBeFocused();
  await expect(page.getByText("Use de 3 a 30 letras, números ou _")).toBeVisible();
  await expect(page.getByLabel("Username")).toHaveValue("com espaço");
});

test("the quest editor explains what is missing", async ({ page }) => {
  await register(page, newAccount("Ana"));
  await page.goto("/nova");
  await page.getByLabel("Pergunta").fill("Curta?");
  await page.getByRole("button", { name: "Publicar quest" }).click();

  await expect(page.getByLabel("Pergunta")).toBeFocused();
  await expect(page.getByLabel("Pergunta")).toHaveAttribute("aria-invalid", "true");
  await expect(page).toHaveURL(/\/nova$/);
});

test("people go down through the levels, answer and react", async ({ page, browser }) => {
  const author = newAccount("Autora");
  await register(page, author);
  const title = `Como 0 pode ser nada ${author.username}?`;
  const path = await createQuest(page, title, "Pense em $\\{\\} = 0$.");
  await expect(page.locator("article .katex").first()).toBeVisible();

  await answer(page, "O zero é um *nome* para a ausência.\n\n<b>sem html</b> e $E = mc^2$");
  const sheet = answersSheet(page);
  const first = sheet.getByRole("article", { name: "Resposta de Autora" });
  await expect(first.locator(".katex")).toBeVisible();
  await expect(first).toContainText("<b>sem html</b>");
  await expect(first.getByRole("button")).toHaveCount(1);
  await expect(first.getByRole("button", { name: "Opções da resposta" })).toBeVisible();
  await expect(sheet.getByRole("button", { name: /^Superfície/ })).toContainText("1");
  await page.keyboard.press("Escape");
  await expect(sheet).toBeHidden();

  await page.getByRole("group", { name: "Níveis de profundidade" }).getByRole("button", { name: "Superfície" }).click();
  await expect(page.getByRole("region", { name: "Superfície" })).toContainText("O zero é um");
  await expect(page.getByRole("button", { name: "Ver respostas" })).toContainText("1");

  await page.getByRole("group", { name: "Níveis de profundidade" }).getByRole("button", { name: "Abismo" }).click();
  await expect(page.locator("article[data-quest]")).toHaveAttribute("data-slide", "4");
  const abyss = page.getByRole("region", { name: "Abismo" });
  await expect(abyss.getByRole("heading", { name: "Ninguém chegou ao Abismo ainda." })).toBeVisible();
  await abyss.getByRole("button", { name: "Responder" }).click();

  await sheet.getByLabel("Sua resposta").fill("O conjunto vazio é o zero.");
  await sheet.getByRole("button", { name: "Publicar resposta" }).click();
  await expect(sheet.getByText(/^(Informe o link|Use um link que comece)/)).toBeVisible();
  await expect(sheet.getByLabel("Link")).toBeFocused();
  await sheet.getByLabel("Link").fill("https://example.com/conjuntos");
  await sheet.getByRole("button", { name: "Publicar resposta" }).click();
  await expect(sheet.getByText("Resposta publicada.")).toBeVisible();
  await expect(sheet.getByRole("link", { name: "example.com" })).toHaveAttribute("rel", /noopener/);
  await sheet.getByRole("button", { name: "Fechar respostas" }).click();
  await expect(abyss).toContainText("O conjunto vazio é o zero.");
  await expectNoSidewaysScroll(page);

  const other = await browser.newContext({ viewport: page.viewportSize(), isMobile: page.viewportSize()!.width < 500 });
  const reader = await other.newPage();
  await reader.goto(path);
  await reader.getByRole("button", { name: "Começar pela Superfície" }).click();
  await expect(reader.locator("article[data-quest]")).toHaveAttribute("data-slide", "1");
  await reader.getByRole("link", { name: /Me fez pensar/ }).click();
  await expect(reader).toHaveURL(/\/entrar\?voltar=.*nivel%3Dsurface/);
  await register(reader, newAccount("Leitor"), `${path}?nivel=surface`);
  await expect(reader).toHaveURL(new RegExp(`${path}\\?nivel=surface`));

  const think = reader.getByRole("button", { name: /Me fez pensar/ });
  await think.click();
  await expect(think).toHaveAttribute("aria-pressed", "true");
  await expect(think).toContainText("1");
  await expect(think).toHaveAttribute("aria-disabled", "false");
  await reader.reload();
  await expect(think).toHaveAttribute("aria-pressed", "true");
  await think.click();
  await expect(think).toContainText("0");
  await other.close();
});

test("a response written for another level opens that level", async ({ page }) => {
  await register(page, newAccount("Ana"));
  await createQuest(page, "O tempo existe fora da nossa cabeça?");
  await page.getByRole("button", { name: "Ver respostas" }).click();
  const sheet = answersSheet(page);
  await sheet.getByRole("button", { name: "Responder na Superfície" }).click();
  await sheet.getByLabel("Nível", { exact: true }).selectOption("orbit");
  await sheet.getByLabel("Sua resposta").fill("Depende do que chamamos de tempo.");
  await sheet.getByRole("button", { name: "Ver prévia" }).click();
  await expect(sheet.getByRole("region", { name: "Prévia da resposta" })).toContainText("Depende do que");
  await sheet.getByRole("button", { name: "Publicar resposta" }).click();

  await expect(sheet.getByRole("button", { name: /^Órbita/ })).toHaveAttribute("aria-pressed", "true");
  await expect(sheet.getByRole("article").filter({ hasText: "Depende do que" })).toBeVisible();
});

test("the feed moves with the keyboard and keeps loading without repeating", async ({ page }) => {
  await page.emulateMedia({ reducedMotion: "reduce" });
  const account = newAccount("Ana");
  await register(page, account);
  await seedQuests(page, account.username, 21);

  await page.goto("/");
  const feed = page.locator("article[data-quest]");
  await expect(feed.first()).toBeVisible();
  const scroller = page.locator("[data-quest]").first().locator("xpath=..");
  await page.keyboard.press("ArrowDown");
  await expect.poll(() => scroller.evaluate((element) => element.scrollTop)).toBeGreaterThan(0);

  const second = feed.nth(1);
  await page.keyboard.press("ArrowRight");
  await expect(second).toHaveAttribute("data-slide", "1");
  await page.keyboard.press("ArrowLeft");
  await expect(second).toHaveAttribute("data-slide", "0");

  const end = page.getByRole("heading", { name: "Você chegou ao fundo do feed." });
  await expect(async () => {
    await scroller.evaluate((element) => element.scrollTo({ top: element.scrollHeight }));
    await expect(end).toBeVisible({ timeout: 1000 });
  }).toPass();
  const ids = await feed.evaluateAll((items) => items.map((item) => item.getAttribute("data-quest")));
  expect(ids.length).toBeGreaterThan(21);
  expect(new Set(ids).size).toBe(ids.length);
  await expectNoSidewaysScroll(page);
});

test("sharing copies the link on a computer", async ({ page, context }, info) => {
  test.skip(info.project.name !== "desktop", "No celular, o navegador abre o próprio compartilhamento");
  await context.grantPermissions(["clipboard-read", "clipboard-write"]);
  await register(page, newAccount("Ana"));
  const path = await createQuest(page, "Por que o céu é azul e não violeta?");

  await page.getByRole("button", { name: "Enviar" }).click();
  await expect(page.getByRole("status").filter({ hasText: "Link copiado" })).toBeVisible();
  expect(await page.evaluate(() => navigator.clipboard.readText())).toBe(new URL(path, page.url()).toString());
});

test("explore filters by area and loads more without repeating", async ({ page }) => {
  const account = newAccount("Ana");
  await register(page, account);
  await seedQuests(page, account.username, 21);

  await page.goto("/explorar");
  await page.getByRole("link", { name: "História da ciência" }).click();
  await expect(page).toHaveURL(/area=historia-ciencia/);
  await expect(page.getByRole("link", { name: "História da ciência" })).toHaveAttribute("aria-current", "page");

  const oldest = page.getByRole("link", { name: new RegExp(`Pergunta ${account.username} 0$`) });
  await expect(async () => {
    if (!(await oldest.isVisible())) {
      await page.getByRole("button", { name: "Mostrar mais quests" }).click({ timeout: 1000 });
    }
    await expect(oldest).toBeVisible({ timeout: 1000 });
  }).toPass();
  const titles = await page.locator("main li a").allTextContents();
  expect(new Set(titles).size).toBe(titles.length);
  await expectNoSidewaysScroll(page);

  await oldest.click();
  await expect(page.getByRole("heading", { level: 1, name: `Pergunta ${account.username} 0` })).toBeVisible();

  await page.goto("/explorar?area=materia");
  await expect(page.getByText("Nenhuma quest nesta área ainda.")).toBeVisible();
});

test("unknown quests answer 404", async ({ page }) => {
  for (const id of ["00000000-0000-7000-8000-000000000000", "nada"]) {
    const response = await page.goto(`/quest/${id}`);
    expect(response?.status()).toBe(404);
    await expect(page.getByRole("heading", { name: "Não encontramos esta página" })).toBeVisible();
  }
});
