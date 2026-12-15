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
  await expect(page.getByRole("link", { name: "Conta" })).toBeVisible();
}

export async function logIn(page: Page, account: Account, password = PASSWORD) {
  await page.getByLabel("E-mail").fill(account.email);
  await page.getByLabel("Senha").fill(password);
  await page.getByRole("button", { name: "Entrar" }).click();
}

export async function createQuest(page: Page, title: string, context = ""): Promise<string> {
  await page.goto("/nova");
  await page.getByLabel("Pergunta").fill(title);
  if (context) {
    await page.getByRole("button", { name: "+ Adicionar contexto" }).click();
    await page.getByLabel("Contexto (opcional)").fill(context);
  }
  await page.getByRole("radio", { name: "Paradoxo" }).check();
  await page.getByRole("checkbox", { name: "Tempo" }).check();
  await page.getByRole("button", { name: "Publicar quest" }).click();
  await expect(page.getByRole("heading", { level: 1, name: title })).toBeVisible();
  return new URL(page.url()).pathname;
}

export function answersSheet(page: Page) {
  return page.getByRole("dialog", { name: "Respostas" });
}

export async function answer(page: Page, body: string) {
  await page.getByRole("button", { name: "Ver respostas" }).click();
  const sheet = answersSheet(page);
  await sheet.getByRole("button", { name: /^Responder (na|no) / }).click();
  await sheet.getByLabel("Sua resposta").fill(body);
  await sheet.getByRole("button", { name: "Publicar resposta" }).click();
  await expect(sheet.getByText("Resposta publicada.")).toBeVisible();
}

export async function seedQuests(page: Page, marker: string, count: number) {
  await page.evaluate(
    async ({ marker, count }) => {
      const { headerName, token } = await (await fetch("/api/auth/csrf")).json();
      for (let i = 0; i < count; i++) {
        await fetch("/api/quests", {
          method: "POST",
          headers: { "Content-Type": "application/json", [headerName]: token },
          body: JSON.stringify({ title: `Pergunta ${marker} ${i}`, type: "steelman", areas: ["historia-ciencia"] }),
        });
      }
    },
    { marker, count },
  );
}

export async function expectNoSidewaysScroll(page: Page) {
  const overflow = await page.evaluate(() => document.documentElement.scrollWidth - document.documentElement.clientWidth);
  expect(overflow).toBe(0);
}
