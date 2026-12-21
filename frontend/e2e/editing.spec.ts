import { expect, test } from "@playwright/test";
import { answer, createQuest, levelTabs, newAccount, register } from "./helpers";

test("the author edits a quest and everyone sees it was edited", async ({ page, browser }) => {
  const author = newAccount("Autora");
  await register(page, author);
  const title = `Por que o tempo passa ${author.username}?`;
  const path = await createQuest(page, title, "Antes");
  const cover = page.locator("article[data-quest]");
  await expect(cover.getByText("editado")).toHaveCount(0);

  await page.getByRole("button", { name: "Opções da quest" }).click();
  await page.getByRole("button", { name: "Editar" }).click();
  await expect(page).toHaveURL(`${path}/editar`);
  await expect(page.getByLabel("Pergunta", { exact: true })).toHaveValue(title);
  await expect(page.getByLabel("Contexto (opcional)")).toHaveValue("Antes");
  await expect(page.getByRole("button", { name: "Paradoxo" })).toBeVisible();
  await expect(page.getByRole("button", { name: "Tempo" })).toBeVisible();

  const edited = `Por que o tempo só anda para a frente ${author.username}?`;
  await page.getByLabel("Pergunta", { exact: true }).fill(edited);
  await page.getByRole("button", { name: "Salvar", exact: true }).click();
  await expect(page).toHaveURL(path);
  await expect(page.getByRole("heading", { level: 1, name: edited })).toBeVisible();
  await expect(cover.getByText("editado")).toBeVisible();

  const visitor = await browser.newPage();
  await visitor.goto(path);
  await expect(visitor.getByRole("heading", { level: 1, name: edited })).toBeVisible();
  await expect(visitor.getByRole("button", { name: "Opções da quest" })).toHaveCount(0);
  await visitor.goto(`${path}/editar`);
  await expect(visitor).toHaveURL(/\/entrar\?voltar=/);
  await visitor.close();
});

test("the author deletes a quest after confirming", async ({ page }) => {
  const author = newAccount("Autora");
  await register(page, author);
  const title = `Uma pergunta para apagar ${author.username}?`;
  const path = await createQuest(page, title);

  await page.getByRole("button", { name: "Opções da quest" }).click();
  await page.getByRole("button", { name: "Apagar" }).click();
  const confirm = page.getByRole("alertdialog", { name: "Apagar esta quest?" });
  await confirm.getByRole("button", { name: "Cancelar" }).click();
  await expect(confirm).toBeHidden();
  await expect(page.getByRole("heading", { level: 1, name: title })).toBeVisible();

  await page.getByRole("button", { name: "Opções da quest" }).click();
  await page.getByRole("button", { name: "Apagar" }).click();
  await confirm.getByRole("button", { name: "Apagar quest" }).click();
  await expect(page).toHaveURL("/");
  await expect(page.getByRole("status").filter({ hasText: "Quest apagada" })).toBeVisible();
  await expect(page.getByText(title)).toHaveCount(0);

  const response = await page.goto(path);
  expect(response?.status()).toBe(404);
});

test("the author edits and deletes an answer on the quest page", async ({ page }) => {
  const author = newAccount("Autora");
  await register(page, author);
  await createQuest(page, `Uma resposta para mudar ${author.username}?`);
  await answer(page, "Primeira versão da minha resposta");

  const sheet = page.getByRole("region", { name: "Superfície" });
  const mine = sheet.getByRole("article", { name: "Resposta de Autora" });
  await mine.getByRole("button", { name: "Opções da resposta" }).click();
  await page.getByRole("button", { name: "Editar" }).click();
  const form = sheet.getByRole("form", { name: "Editar resposta" });
  await expect(form.getByLabel("Nível")).toBeDisabled();
  await expect(form.getByLabel("Sua resposta")).toHaveValue("Primeira versão da minha resposta");
  await form.getByLabel("Sua resposta").fill("Segunda versão da minha resposta");
  await form.getByRole("button", { name: "Salvar alterações" }).click();
  await expect(page.getByRole("status").filter({ hasText: "Resposta atualizada." })).toBeVisible();
  await expect(mine).toContainText("Segunda versão da minha resposta");
  await expect(mine.getByText("editado")).toBeVisible();

  await mine.getByRole("button", { name: "Opções da resposta" }).click();
  await page.getByRole("button", { name: "Apagar" }).click();
  await page.getByRole("alertdialog", { name: "Apagar esta resposta?" }).getByRole("button", { name: "Apagar resposta" }).click();
  await expect(page.getByRole("status").filter({ hasText: "Resposta apagada." })).toBeVisible();
  await expect(mine).toHaveCount(0);
  await expect(levelTabs(page).getByRole("button", { name: /^Superfície/ })).toContainText("0");
});
