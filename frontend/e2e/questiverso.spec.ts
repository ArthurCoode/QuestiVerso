import { expect, test } from "@playwright/test";
import { answer, answersSheet, chooseType, createQuest, expectNoSidewaysScroll, levelTabs, logIn, newAccount, register, seedQuests } from "./helpers";

test("a visitor is sent to log in and comes back to where they were", async ({ page }) => {
  await page.goto("/");
  await page.getByRole("navigation", { name: "Principal" }).getByRole("link", { name: "Criar quest" }).click();
  await expect(page).toHaveURL(/\/entrar\?voltar=%2Fnova/);

  const account = newAccount("Ana");
  await page.getByRole("link", { name: "Crie a sua" }).click();
  await register(page, account, "/nova");
  await expect(page).toHaveURL(/\/nova$/);

  await page.getByRole("link", { name: "Perfil" }).click();
  await expect(page.getByText(`@${account.username}`, { exact: true })).toBeVisible();
  await page.getByRole("link", { name: "Configurações" }).click();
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
  await page.getByLabel("Nome de usuário").fill("com espaço");
  await page.getByRole("button", { name: "Criar conta" }).click();

  await expect(page.getByLabel("Nome de exibição")).toBeFocused();
  await expect(page.getByText("Use de 3 a 30 letras, números ou _")).toBeVisible();
  await expect(page.getByLabel("Nome de usuário")).toHaveValue("com espaço");

  await page.keyboard.type("Maria");
  await expect(page.getByLabel("Nome de exibição")).toBeFocused();
  await expect(page.getByLabel("Nome de exibição")).toHaveValue("Maria");
  await expect(page.getByLabel("Nome de usuário")).toHaveValue("com espaço");
});

test("a quest being written survives leaving the page", async ({ page }) => {
  await register(page, newAccount("Ana"));
  await page.goto("/nova");
  const question = page.getByLabel("Pergunta", { exact: true });
  await question.fill("Por que o céu fica laranja no fim da tarde?");
  await page.goto("/explorar");
  await page.goto("/nova");
  await expect(question).toHaveValue("Por que o céu fica laranja no fim da tarde?");

  await page.getByRole("button", { name: "Cancelar" }).click();
  const discard = page.getByRole("alertdialog", { name: "Descartar esta quest?" });
  await discard.getByRole("button", { name: "Cancelar" }).click();
  await expect(discard).toBeHidden();
  await expect(question).toHaveValue("Por que o céu fica laranja no fim da tarde?");

  await page.getByRole("button", { name: "Cancelar" }).click();
  await discard.getByRole("button", { name: "Descartar" }).click();
  await expect(page).not.toHaveURL(/\/nova$/);
  await page.goto("/nova");
  await expect(question).toHaveValue("");

  await page.getByRole("button", { name: "Cancelar" }).click();
  await expect(discard).toHaveCount(0);
  await expect(page).not.toHaveURL(/\/nova$/);
});

test("the quest editor says what is missing before publishing", async ({ page }) => {
  await register(page, newAccount("Ana"));
  await page.goto("/nova");
  const publish = page.getByRole("button", { name: "Publicar", exact: true });
  await page.getByLabel("Pergunta", { exact: true }).fill("Curta?");
  await expect(publish).toBeDisabled();
  await expect(page.getByText("Falta: a pergunta (10+ caracteres), o tipo, 1 a 3 áreas")).toBeVisible();

  await page.getByLabel("Pergunta", { exact: true }).fill("Por que bocejar é contagioso?");
  await chooseType(page, "Como e por quê");
  await expect(page.getByText("Falta: 1 a 3 áreas")).toBeVisible();
  await page.getByRole("button", { name: "Escolher áreas" }).click();
  const areas = page.getByRole("dialog", { name: /^Áreas/ });
  for (const name of ["Mente", "Universo", "Tempo"]) {
    await areas.getByRole("checkbox", { name }).check();
  }
  await expect(areas.getByRole("checkbox", { name: "Matéria" })).toBeDisabled();
  await areas.getByRole("button", { name: "Pronto" }).click();
  await expect(page.getByText("Pronto para publicar.")).toBeVisible();
  await expect(publish).toBeEnabled();
  await expectNoSidewaysScroll(page);

  await page.getByRole("button", { name: "Cancelar" }).click();
  await page.getByRole("alertdialog").getByRole("button", { name: "Descartar" }).click();
  await expect(page).not.toHaveURL(/\/nova$/);
});

test("people go down through the levels, answer and react", async ({ page, browser }) => {
  const author = newAccount("Autora");
  await register(page, author);
  const title = `Como 0 pode ser nada ${author.username}?`;
  const path = await createQuest(page, title, "Pense em $\\{\\} = 0$.");
  await expect(page.locator("article .katex").first()).toBeVisible();

  await answer(page, "O zero é um *nome* para a ausência.\n\n<b>sem html</b> e $E = mc^2$");
  const surface = page.getByRole("region", { name: "Superfície" });
  const first = surface.getByRole("article", { name: "Resposta de Autora" });
  await expect(first.locator(".katex")).toBeVisible();
  await expect(first).toContainText("<b>sem html</b>");
  await expect(first.getByRole("button")).toHaveCount(2);
  await expect(first.getByRole("button", { name: /Fez pensar/ })).toBeDisabled();
  await expect(first.getByRole("button", { name: "Opções da resposta" })).toBeVisible();
  await expect(levelTabs(page).getByRole("button", { name: /^Superfície/ })).toContainText("1");

  await levelTabs(page).getByRole("button", { name: /^Abismo/ }).click();
  await expect(page).toHaveURL(/nivel=abyss/);
  const abyss = page.getByRole("region", { name: "Abismo" });
  await expect(abyss.getByText("Ninguém respondeu neste nível ainda.")).toBeVisible();
  await abyss.getByRole("button", { name: "Responder no Abismo" }).click();

  await abyss.getByLabel("Sua resposta").fill("O conjunto vazio é o zero.");
  await abyss.getByRole("button", { name: "Publicar resposta" }).click();
  await expect(abyss.getByText(/^(Informe o link|Use um link que comece)/)).toBeVisible();
  await expect(abyss.getByLabel("Link")).toBeFocused();
  await abyss.getByLabel("Link").fill("https://example.com/conjuntos");
  await abyss.getByRole("button", { name: "Publicar resposta" }).click();
  await expect(page.getByRole("status").filter({ hasText: "Resposta publicada." })).toBeVisible();
  await expect(abyss).toContainText("O conjunto vazio é o zero.");
  await expect(abyss.getByRole("link", { name: "example.com" })).toHaveAttribute("rel", /noopener/);
  await expectNoSidewaysScroll(page);

  const other = await browser.newContext({ viewport: page.viewportSize(), isMobile: page.viewportSize()!.width < 500 });
  const reader = await other.newPage();
  await reader.goto(path);
  await expect(reader.getByRole("link", { name: "Entrar para responder" })).toBeVisible();
  await reader.getByRole("link", { name: /Me fez pensar/ }).click();
  await expect(reader).toHaveURL(/\/entrar\?voltar=.*nivel%3Dsurface/);
  await register(reader, newAccount("Leitor"), `${path}?nivel=surface`);
  await expect(reader).toHaveURL(new RegExp(`${path}$`));
  await expect(levelTabs(reader).getByRole("button", { name: /^Superfície/ })).toHaveAttribute("aria-pressed", "true");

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
  await page.getByRole("button", { name: "Responder na Superfície" }).click();
  await page.getByLabel("Nível", { exact: true }).selectOption("orbit");
  await page.getByLabel("Sua resposta").fill("Depende do que chamamos de tempo.");
  await page.getByRole("button", { name: "Ver prévia" }).click();
  await expect(page.getByRole("region", { name: "Prévia da resposta" })).toContainText("Depende do que");
  await page.getByRole("button", { name: "Publicar resposta" }).click();

  await expect(levelTabs(page).getByRole("button", { name: /^Órbita/ })).toHaveAttribute("aria-pressed", "true");
  await expect(page.getByRole("region", { name: "Órbita" }).getByRole("article").filter({ hasText: "Depende do que" })).toBeVisible();
});

test("the feed is a timeline that keeps loading without repeating", async ({ page }) => {
  const account = newAccount("Ana");
  await register(page, account);
  await seedQuests(page, account.username, 21);

  await page.goto("/");
  const feed = page.locator("article[data-quest]");
  await expect(feed.first()).toBeVisible();
  await expect(page.getByRole("navigation", { name: "Feeds" }).getByRole("link", { name: "Para você" })).toHaveAttribute("aria-current", "page");

  const end = page.getByRole("heading", { name: "Você chegou ao fim." });
  await expect(async () => {
    await page.getByText(/Carregando mais quests|Você chegou ao fim/).scrollIntoViewIfNeeded();
    await expect(end).toBeVisible({ timeout: 1000 });
  }).toPass();
  const ids = await feed.evaluateAll((items) => items.map((item) => item.getAttribute("data-quest")));
  expect(ids.length).toBeGreaterThan(21);
  expect(new Set(ids).size).toBe(ids.length);
  await expectNoSidewaysScroll(page);

  const card = feed.filter({ hasText: `Pergunta ${account.username} 3` }).first();
  await card.getByRole("button", { name: "Descer na toca" }).click();
  await expect(answersSheet(page)).toBeVisible();
  await page.keyboard.press("Escape");
  await expect(answersSheet(page)).toBeHidden();
  await card.getByText(`Pergunta ${account.username} 3`).click();
  await expect(page.getByRole("heading", { level: 1, name: `Pergunta ${account.username} 3` })).toBeVisible();
});

test("the feed breaks the rhythm with a fact that turns into a quest", async ({ page }) => {
  const account = newAccount("Ana");
  await register(page, account);
  await seedQuests(page, account.username, 6);

  await page.goto("/");
  const fact = page.getByRole("region", { name: "Você sabia?" }).first();
  await expect(fact).toBeVisible();
  const before = await fact.evaluate((section) => {
    let count = 0;
    for (let node = section.previousElementSibling; node; node = node.previousElementSibling) {
      if (node.matches("article[data-quest]")) {
        count += 1;
      }
    }
    return count;
  });
  expect(before).toBe(5);

  const question = (await fact.locator("b").textContent())!;
  await fact.getByRole("link", { name: "Criar quest sobre isso" }).click();
  await expect(page).toHaveURL(/\/nova\?pergunta=/);
  await expect(page.getByLabel("Pergunta", { exact: true })).toHaveValue(question);
});

test("sharing copies the link on a computer", async ({ page, context }, info) => {
  test.skip(info.project.name !== "desktop", "No celular, o navegador abre o próprio compartilhamento");
  await context.grantPermissions(["clipboard-read", "clipboard-write"]);
  await register(page, newAccount("Ana"));
  const path = await createQuest(page, "Por que o céu é azul e não violeta?");

  await page.getByRole("button", { name: "Enviar", exact: true }).click();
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

test("the explore search finds quests as well as people", async ({ page }) => {
  const account = newAccount("Ana");
  await register(page, account);
  await seedQuests(page, account.username, 1);

  await page.goto("/explorar");
  await page.getByRole("searchbox", { name: "Buscar quests e pessoas" }).fill(`pergunta ${account.username}`);
  const quests = page.getByRole("region", { name: "Quests encontradas" });
  await quests.getByRole("link", { name: new RegExp(`Pergunta ${account.username} 0`) }).click();
  await expect(page.getByRole("heading", { level: 1, name: `Pergunta ${account.username} 0` })).toBeVisible();
});
