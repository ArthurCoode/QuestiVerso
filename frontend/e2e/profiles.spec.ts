import { expect, test } from "@playwright/test";
import { answer, createQuest, newAccount, register } from "./helpers";

test("people edit their profile and see their quests and answers on it", async ({ page }) => {
  const account = newAccount("Ana");
  await register(page, account);
  const title = `Por que o céu é azul ${account.username}?`;
  await createQuest(page, title);
  await answer(page, "Porque a luz azul se espalha mais.");

  await page.goto("/conta");
  await page.getByLabel("Nome de exibição").fill("Ana Lúcia");
  await page.getByLabel("Bio").fill("Curiosa sobre o céu.");
  await page.getByRole("button", { name: "Salvar perfil" }).click();
  await expect(page.getByText("Perfil atualizado.")).toBeVisible();

  await page.getByRole("link", { name: "Ver seu perfil" }).click();
  await expect(page).toHaveURL(`/u/${account.username}`);
  await expect(page.getByRole("heading", { level: 1, name: "Ana Lúcia" })).toBeVisible();
  await expect(page.getByText("Curiosa sobre o céu.")).toBeVisible();
  const stats = page.getByRole("list", { name: "Números do perfil" });
  await expect(stats).toContainText("1 quest");
  await expect(stats).toContainText("1 resposta");
  await expect(page.getByRole("link", { name: "Editar perfil" })).toBeVisible();
  await expect(page.getByRole("list", { name: "Quests" }).getByRole("link", { name: new RegExp(title.replace("?", "\\?")) })).toBeVisible();

  await page.getByRole("navigation", { name: "Conteúdo do perfil" }).getByRole("link", { name: "Respostas" }).click();
  const answers = page.getByRole("list", { name: "Respostas" });
  await expect(answers).toContainText("Porque a luz azul se espalha mais.");
  await answers.getByRole("link").first().click();
  await expect(page).toHaveURL(/\/quest\/.+\?nivel=surface/);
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
