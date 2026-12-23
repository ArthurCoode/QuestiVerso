import { expect, test, type Page } from "@playwright/test";
import fs from "node:fs";
import { answer, createQuest, newAccount, register } from "./helpers";

async function forgetTerms(page: Page) {
  await page.evaluate(async () => {
    const { headerName, token } = await (await fetch("/api/auth/csrf")).json();
    const response = await fetch("/api/e2e/me/terms", { method: "DELETE", headers: { [headerName]: token } });
    if (!response.ok) {
      throw new Error(`reset failed: ${response.status}`);
    }
  });
}

test("signing up asks for the terms and links to them", async ({ page }) => {
  const account = newAccount("Termos");
  await page.goto("/cadastro");
  await page.getByLabel("Nome de exibição").fill(account.name);
  await page.getByLabel("Nome de usuário").fill(account.username);
  await page.getByLabel("Data de nascimento").fill("1990-05-20");
  await page.getByLabel("E-mail").fill(account.email);
  await page.getByLabel("Senha").fill("uma senha bem longa");
  await page.getByRole("button", { name: "Criar conta" }).click();

  const consent = page.getByRole("checkbox", { name: /aceito os Termos de Uso/ });
  await expect(consent).toBeFocused();
  await expect(page.getByText("Aceite os Termos de Uso e a Política de Privacidade para criar a conta")).toBeVisible();
  await expect(page.getByRole("link", { name: "Termos de Uso" })).toHaveAttribute("href", "/termos");
  await expect(page.getByRole("link", { name: "Política de Privacidade" })).toHaveAttribute("href", "/privacidade");

  await consent.check();
  await page.getByRole("button", { name: "Criar conta" }).click();
  await expect(page.getByRole("link", { name: "Perfil" })).toBeVisible();
});

test("the legal pages explain the rules and name who to contact", async ({ page }) => {
  await page.goto("/privacidade");
  await expect(page.getByRole("heading", { level: 1, name: "Política de Privacidade" })).toBeVisible();
  await expect(page.getByText("Equipe QuestiVerso de teste")).toBeVisible();
  await expect(page.getByRole("link", { name: "privacidade@example.com" }).first()).toHaveAttribute("href", "mailto:privacidade@example.com");
  await expect(page.locator("link[rel=canonical]")).toHaveAttribute("href", "https://questi-verso.vercel.app/privacidade");
  await page.getByRole("link", { name: "Termos de Uso" }).last().click();
  await expect(page.getByRole("heading", { level: 1, name: "Termos de Uso" })).toBeVisible();
  await expect(page.getByRole("heading", { name: "5. Regras de convivência" })).toBeVisible();
});

test("people who have not accepted the current terms are asked again", async ({ page }) => {
  await register(page, newAccount("Aceite"));
  await forgetTerms(page);
  await page.reload();

  const gate = page.getByRole("dialog", { name: "Atualizamos nossos termos" });
  await expect(gate).toBeVisible();
  await page.keyboard.press("Escape");
  await expect(gate).toBeVisible();

  await page.goto("/privacidade");
  await expect(page.getByRole("heading", { level: 1, name: "Política de Privacidade" })).toBeVisible();
  await expect(gate).toBeHidden();

  await page.goto("/");
  await gate.getByRole("button", { name: "Li e aceito" }).click();
  await expect(gate).toBeHidden();
  await page.reload();
  await expect(page.getByRole("link", { name: "Perfil" })).toBeVisible();
  await expect(gate).toBeHidden();
});

test("people download their data and delete their account", async ({ page }, info) => {
  const account = newAccount("Saida");
  await register(page, account);
  const quest = await createQuest(page, "Por que o mar é salgado e a chuva não?", "Uma quest que vai sumir.");
  await answer(page, "Porque a evaporação deixa o sal para trás.");

  await page.goto("/configuracoes");
  const download = page.waitForEvent("download");
  await page.getByRole("link", { name: "Baixar meus dados" }).click();
  const file = await download;
  expect(file.suggestedFilename()).toMatch(new RegExp(`^questiverso-dados-${account.username}-\\d{4}-\\d{2}-\\d{2}\\.json$`));
  const data = JSON.parse(fs.readFileSync(await file.path(), "utf8"));
  expect(data.account.email).toBe(account.email);
  expect(data.quests[0].title).toBe("Por que o mar é salgado e a chuva não?");

  await page.evaluate(() => window.localStorage.setItem("questiverso:rascunho-quest:teste", "{}"));
  await page.getByRole("button", { name: "Excluir minha conta" }).click();
  const sheet = page.getByRole("dialog", { name: "Excluir sua conta?" });
  await expect(sheet).toBeVisible();
  await sheet.getByLabel("Digite sua senha para confirmar").fill("não é a senha");
  await sheet.getByRole("button", { name: "Excluir para sempre" }).click();
  await expect(sheet.getByText("A senha não confere")).toBeVisible();
  await sheet.getByLabel("Digite sua senha para confirmar").fill("uma senha bem longa");
  await sheet.getByRole("button", { name: "Excluir para sempre" }).click();

  await expect(page.getByRole("status").filter({ hasText: "Sua conta foi excluída." })).toBeVisible();
  expect(await page.evaluate(() => Object.keys(window.localStorage).filter((key) => key.startsWith("questiverso:")))).toEqual([]);
  await expect(page.getByRole("navigation", { name: "Principal" }).getByRole("link", { name: "Entrar", exact: true })).toBeVisible();

  const visitor = await (await page.context().browser()!.newContext({ ...info.project.use })).newPage();
  await visitor.goto(`/u/${account.username}`);
  await expect(visitor.getByRole("heading", { level: 1 })).not.toHaveText(account.name);
  expect((await visitor.goto(quest))?.status()).not.toBe(200);
});

test("the site passes the real visitor address to the backend", async ({ page, request }) => {
  await page.goto("/entrar");
  const report = (address: string) =>
    page.evaluate(async (ip) => {
      const { headerName, token } = await (await fetch("/api/auth/csrf")).json();
      const response = await fetch("/api/client-errors", {
        method: "POST",
        headers: { [headerName]: token, "Content-Type": "application/json", "x-real-ip": ip },
        body: JSON.stringify({ source: "unhandled", message: "teste de endereço", path: "/entrar" }),
      });
      return response.status;
    }, address);
  const first = `203.0.113.${Math.floor(Math.random() * 200) + 20}`;
  for (let i = 0; i < 20; i++) {
    expect(await report(first)).toBe(204);
  }
  expect(await report(first)).toBe(429);
  expect(await report("198.51.100.250")).toBe(204);
  expect((await request.get("/api/system/health")).status()).toBe(200);
});
