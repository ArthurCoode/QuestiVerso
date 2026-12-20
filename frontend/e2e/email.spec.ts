import { expect, test, type Page } from "@playwright/test";
import { logIn, newAccount, register, skipOpening } from "./helpers";

async function mailCode(page: Page, to: string): Promise<{ subject: string; code: string }> {
  const response = await page.request.get(`/api/e2e/mail?to=${encodeURIComponent(to)}`);
  expect(response.ok()).toBeTruthy();
  return response.json();
}

test("new people confirm their email from the link they receive", async ({ page }) => {
  const account = newAccount("Confirma");
  await register(page, account);

  const banner = page.getByRole("complementary", { name: "Confirme seu e-mail" });
  await expect(banner).toContainText(account.email);
  expect((await mailCode(page, account.email)).subject).toBe("Confirme seu e-mail no QuestiVerso");

  await banner.getByRole("button", { name: "Reenviar e-mail" }).click();
  await expect(banner.getByRole("status")).toHaveText(`Enviamos um novo link para ${account.email}.`);
  const { code } = await mailCode(page, account.email);

  await page.goto(`/confirmar-email?codigo=${code}`);
  await expect(page.getByRole("complementary", { name: "Confirme seu e-mail" })).toBeHidden();
  await page.getByRole("button", { name: "Confirmar meu e-mail" }).click();
  await expect(page.getByRole("status")).toContainText("E-mail confirmado");
  await page.getByRole("button", { name: "Ir para o início" }).click();
  await expect(page).toHaveURL(/\/$/);
  await expect(page.getByRole("complementary", { name: "Confirme seu e-mail" })).toBeHidden();

  await page.goto(`/confirmar-email?codigo=${code}`);
  await page.getByRole("button", { name: "Confirmar meu e-mail" }).click();
  await expect(page.getByRole("alert").filter({ hasText: "expirou ou já foi usado" })).toBeVisible();
});

test("people who forgot their password choose a new one by email", async ({ page }) => {
  const account = newAccount("Esqueceu");
  await register(page, account);
  await page.context().clearCookies();
  await skipOpening(page);

  await page.goto("/entrar");
  await page.getByRole("link", { name: "Esqueci minha senha" }).click();
  await expect(page.getByRole("heading", { level: 1, name: "Esqueci a senha" })).toBeVisible();
  await page.getByLabel("E-mail da conta").fill(account.email);
  await page.getByRole("button", { name: "Enviar link" }).click();
  await expect(page.getByRole("status")).toContainText(`Se existir uma conta com ${account.email}`);

  const { subject, code } = await mailCode(page, account.email);
  expect(subject).toBe("Crie uma nova senha no QuestiVerso");

  await page.goto(`/nova-senha?codigo=${code}`);
  await page.getByLabel("Sua nova senha").fill("curta");
  await page.getByRole("button", { name: "Salvar nova senha" }).click();
  await expect(page.getByText("A senha precisa ter pelo menos 10 caracteres")).toBeVisible();
  await page.getByLabel("Sua nova senha").fill("outra senha bem longa");
  await page.getByRole("button", { name: "Salvar nova senha" }).click();

  await expect(page).toHaveURL(/\/entrar\?aviso=senha-trocada$/);
  await expect(page.getByRole("status")).toHaveText("Senha nova salva. Entre com ela para continuar.");
  await logIn(page, account, "uma senha bem longa");
  await expect(page.getByRole("alert").filter({ hasText: /senha/i })).toBeVisible();
  await logIn(page, account, "outra senha bem longa");
  await expect(page.getByRole("link", { name: "Perfil" })).toBeVisible();
  await expect(page.getByRole("complementary", { name: "Confirme seu e-mail" })).toBeHidden();

  await page.goto(`/nova-senha?codigo=${code}`);
  await page.getByLabel("Sua nova senha").fill("mais uma senha longa");
  await page.getByRole("button", { name: "Salvar nova senha" }).click();
  await expect(page.getByRole("alert").filter({ hasText: "expirou ou já foi usado" })).toBeVisible();
  await expect(page.getByRole("link", { name: "Peça um novo link" })).toHaveAttribute("href", "/esqueci-a-senha");
});
