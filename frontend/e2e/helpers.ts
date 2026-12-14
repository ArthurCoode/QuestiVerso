import { expect, type Page } from "@playwright/test";

const PASSWORD = "uma senha bem longa";

export type Account = { username: string; name: string; email: string };

let counter = 0;

export function newAccount(name: string): Account {
  const username = `t${Date.now().toString(36)}_${process.pid.toString(36)}_${counter++}`;
  return { username, name, email: `${username}@example.com` };
}

export async function register(page: Page, account: Account, returnTo = "/") {
  await page.goto(`/cadastro?voltar=${encodeURIComponent(returnTo)}`);
  await page.getByLabel("Nome de exibição").fill(account.name);
  await page.getByLabel("Username").fill(account.username);
  await page.getByLabel("Data de nascimento").fill("1990-05-20");
  await page.getByLabel("E-mail").fill(account.email);
  await page.getByLabel("Senha").fill(PASSWORD);
  await page.getByRole("button", { name: "Criar conta" }).click();
  await expect(page.getByRole("button", { name: "Sair" })).toBeVisible();
}

export async function logIn(page: Page, account: Account, password = PASSWORD) {
  await page.getByLabel("E-mail").fill(account.email);
  await page.getByLabel("Senha").fill(password);
  await page.getByRole("button", { name: "Entrar" }).click();
}

export async function createQuest(page: Page, title: string, context = ""): Promise<string> {
  await page.goto("/nova");
  await page.getByLabel("Pergunta").fill(title);
  await page.getByLabel("Contexto").fill(context);
  await page.getByRole("radio", { name: "Paradoxo" }).check();
  await page.getByRole("checkbox", { name: "Tempo" }).check();
  await page.getByRole("button", { name: "Publicar quest" }).click();
  await expect(page.getByRole("heading", { level: 1, name: title })).toBeVisible();
  return new URL(page.url()).pathname;
}

export async function answer(page: Page, body: string) {
  await page.getByRole("button", { name: "Responder", exact: true }).click();
  await page.getByLabel("Sua resposta").fill(body);
  await page.getByRole("button", { name: "Publicar resposta" }).click();
  await expect(page.getByText("Resposta publicada.")).toBeVisible();
}

export async function expectNoSidewaysScroll(page: Page) {
  const overflow = await page.evaluate(() => document.documentElement.scrollWidth - document.documentElement.clientWidth);
  expect(overflow).toBe(0);
}
