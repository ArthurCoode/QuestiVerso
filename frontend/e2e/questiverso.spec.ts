import { expect, test } from "@playwright/test";
import { answer, createQuest, expectNoSidewaysScroll, logIn, newAccount, register } from "./helpers";

test("a visitor is sent to log in and comes back to where they were", async ({ page }) => {
  await page.goto("/");
  await page.getByRole("link", { name: "Criar quest" }).click();
  await expect(page).toHaveURL(/\/entrar\?voltar=%2Fnova/);

  const account = newAccount("Ana");
  await page.getByRole("link", { name: "Crie a sua" }).click();
  await register(page, account, "/nova");
  await expect(page).toHaveURL(/\/nova$/);

  await page.getByRole("button", { name: "Sair" }).click();
  await expect(page.getByRole("link", { name: "Entrar" })).toBeVisible();

  await page.goto("/entrar?voltar=%2Fnova");
  await logIn(page, account, "senha errada");
  await expect(page.getByText("E-mail ou senha inválidos")).toBeVisible();
  await expect(page.getByLabel("E-mail")).toHaveValue(account.email);

  await logIn(page, account);
  await expect(page).toHaveURL(/\/nova$/);
});

test("login never sends people to another site", async ({ page }) => {
  const account = newAccount("Ana");
  await register(page, account, "//example.org/roubo");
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

test("people go down through the levels, answer and react", async ({ page, browser }) => {
  const author = newAccount("Autora");
  await register(page, author);
  const title = `Como 0 pode ser nada ${author.username}?`;
  const path = await createQuest(page, title, "Pense em $\\{\\} = 0$.");
  await expect(page.locator(".katex").first()).toBeVisible();

  await answer(page, "O zero é um *nome* para a ausência.\n\n<b>sem html</b> e $E = mc^2$");
  const first = page.getByRole("article").filter({ hasText: "O zero é um" });
  await expect(first.locator(".katex")).toBeVisible();
  await expect(first).toContainText("<b>sem html</b>");
  await expect(first.getByRole("button")).toHaveCount(0);
  await expect(page.getByRole("link", { name: /Superfície/ })).toContainText("1 resposta");

  await page.getByRole("link", { name: /Abismo/ }).click();
  await expect(page).toHaveURL(/nivel=abyss/);
  await expect(page.getByText("Ninguém respondeu neste nível ainda.")).toBeVisible();

  await page.getByRole("button", { name: "Responder", exact: true }).click();
  await page.getByLabel("Sua resposta").fill("O conjunto vazio é o zero.");
  await page.getByRole("button", { name: "Publicar resposta" }).click();
  await expect(page.getByText(/^(Informe o link|Use um link que comece)/)).toBeVisible();
  await expect(page.getByLabel("Link")).toBeFocused();
  await page.getByLabel("Link").fill("https://example.com/conjuntos");
  await page.getByRole("button", { name: "Publicar resposta" }).click();
  await expect(page.getByRole("link", { name: "example.com" })).toHaveAttribute("rel", /noopener/);
  await expectNoSidewaysScroll(page);

  const other = await browser.newContext({ viewport: page.viewportSize() });
  const reader = await other.newPage();
  await reader.goto(path);
  await reader.getByRole("article").getByRole("link", { name: /Me fez pensar/ }).click();
  await expect(reader).toHaveURL(/\/entrar\?voltar=/);
  await register(reader, newAccount("Leitor"), path);
  await expect(reader).toHaveURL(new RegExp(path));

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
  await page.getByRole("button", { name: "Responder", exact: true }).click();
  await page.getByLabel("Nível", { exact: true }).selectOption("orbit");
  await page.getByLabel("Sua resposta").fill("Depende do que chamamos de tempo.");
  await page.getByRole("button", { name: "Ver prévia" }).click();
  await expect(page.getByRole("region", { name: "Prévia da resposta" })).toContainText("Depende do que");
  await page.getByRole("button", { name: "Publicar resposta" }).click();

  await expect(page).toHaveURL(/nivel=orbit/);
  await expect(page.getByRole("article").filter({ hasText: "Depende do que" })).toBeVisible();
});

test("the list filters and loads more without repeating", async ({ page }) => {
  const account = newAccount("Ana");
  await register(page, account);
  await page.evaluate(async (marker) => {
    const { headerName, token } = await (await fetch("/api/auth/csrf")).json();
    for (let i = 0; i < 21; i++) {
      await fetch("/api/quests", {
        method: "POST",
        headers: { "Content-Type": "application/json", [headerName]: token },
        body: JSON.stringify({ title: `Pergunta ${marker} ${i}`, type: "steelman", areas: ["historia-ciencia"] }),
      });
    }
  }, account.username);

  await page.goto("/");
  await page.getByRole("link", { name: "História da ciência" }).click();
  await expect(page).toHaveURL(/area=historia-ciencia/);
  await page.getByLabel("Tipo").selectOption("steelman");
  await expect(page).toHaveURL(/tipo=steelman/);
  await expect(page.getByRole("heading", { level: 2 })).toHaveCount(20);

  const oldest = page.getByRole("heading", { level: 2, name: `Pergunta ${account.username} 0`, exact: true });
  await expect(async () => {
    if (!(await oldest.isVisible())) {
      await page.getByRole("button", { name: "Mostrar mais quests" }).click({ timeout: 1000 });
    }
    await expect(oldest).toBeVisible({ timeout: 1000 });
  }).toPass();
  const titles = await page.getByRole("heading", { level: 2 }).allTextContents();
  expect(new Set(titles).size).toBe(titles.length);
  await expectNoSidewaysScroll(page);

  await page.goto("/?area=materia&tipo=frontier");
  await expect(page.getByText("Nenhuma quest por aqui ainda.")).toBeVisible();
});

test("unknown quests answer 404", async ({ page }) => {
  for (const id of ["00000000-0000-7000-8000-000000000000", "nada"]) {
    const response = await page.goto(`/quest/${id}`);
    expect(response?.status()).toBe(404);
    await expect(page.getByRole("heading", { name: "Não encontramos esta página" })).toBeVisible();
  }
});
