import { expect, test, type Page } from "@playwright/test";
import { logIn, newAccount, register, skipOpening } from "./helpers";

async function becomeTeenager(page: Page, guardianEmail: string) {
  await page.evaluate(async (email) => {
    const { headerName, token } = await (await fetch("/api/auth/csrf")).json();
    const response = await fetch(`/api/e2e/me/teenager?guardianEmail=${encodeURIComponent(email)}`, { method: "PUT", headers: { [headerName]: token } });
    if (!response.ok) {
      throw new Error(`teenager setup failed: ${response.status}`);
    }
  }, guardianEmail);
}

test("a guardian confirms their age, authorizes a teenager and sets limits", async ({ page, browser }, info) => {
  test.setTimeout(120_000);
  const teen = newAccount("Ana");
  const guardian = newAccount("Rita");
  await register(page, teen);
  await becomeTeenager(page, guardian.email);
  await page.goto("/configuracoes");
  await expect(page.getByText("Falta a autorização do seu responsável.")).toBeVisible();
  await expect(page.getByRole("heading", { name: "Seu responsável" })).toBeVisible();
  await expect(page.getByText(/Convite enviado para/)).toBeVisible();

  const mail = await (await page.request.get(`/api/e2e/mail?to=${encodeURIComponent(guardian.email)}`)).json();
  const code = /autorizar\?codigo=([A-Za-z0-9_-]+)/.exec(mail.text)?.[1];
  expect(code).toBeTruthy();

  const context = await browser.newContext({ ...info.project.use, baseURL: info.project.use.baseURL, storageState: info.project.use.storageState });
  const adult = await context.newPage();
  await register(adult, guardian);
  await adult.goto(`/autorizar?codigo=${code}`);
  await expect(adult.getByText(/indicou você como responsável/)).toBeVisible();
  await adult.getByRole("button", { name: "Confirmar minha idade" }).click();
  await expect(adult).toHaveURL(/\/verificar-idade\/teste/);
  await adult.getByRole("button", { name: "Simular pessoa adulta" }).click();
  await expect(adult).toHaveURL(/\/autorizar\?codigo=/);
  await adult.getByRole("button", { name: `Autorizar ${teen.name}` }).click();
  await expect(adult.getByText(`Pronto. ${teen.name} já pode publicar.`)).toBeVisible();

  await adult.getByRole("link", { name: "Abrir o painel do responsável" }).click();
  await adult.getByRole("link", { name: new RegExp(teen.name) }).click();
  await expect(adult.getByRole("heading", { name: teen.name, level: 1 })).toBeVisible();
  await expect(adult.getByText("Responsável autorizou a conta")).toBeVisible();

  await adult.getByRole("switch", { name: "Limite de tempo por dia" }).check();
  await adult.getByLabel("Minutos por dia").fill("5");
  await adult.getByRole("button", { name: "Salvar limites" }).click();
  await expect(adult.getByText("Use de 15 minutos a 8 horas")).toBeVisible();
  await adult.getByLabel("Minutos por dia").fill("90");
  const rest = adult.getByRole("switch", { name: "Horário de descanso" });
  if (await rest.isChecked()) {
    await rest.uncheck();
  }
  await adult.getByRole("button", { name: "Salvar limites" }).click();
  await expect(adult.getByText("Limites salvos.")).toBeVisible();

  await adult.getByRole("button", { name: "Pausar a conta" }).click();
  await expect(adult.getByRole("button", { name: "Liberar a conta" })).toBeVisible();

  await page.goto("/configuracoes");
  await expect(page.getByText(/responsável desde/)).toBeVisible();
  await expect(page.getByText("Limite de 1 h 30 min por dia")).toBeVisible();
  await adult.getByRole("button", { name: "Liberar a conta" }).click();
  await expect(adult.getByRole("button", { name: "Pausar a conta" })).toBeVisible();
  await context.close();
});

test("only the guardian can open the guardian panel of a teenager", async ({ page }) => {
  await register(page, newAccount("Curioso"));
  const response = await page.goto("/responsavel/alguem-que-nao-existe");
  expect(response?.status()).toBe(404);
  await page.goto("/responsavel");
  await expect(page.getByText(/Quando um adolescente indicar você como responsável/)).toBeVisible();
});

test("the guardian link asks visitors to sign in first", async ({ page }) => {
  const teen = newAccount("Bia");
  const guardian = newAccount("Rui");
  await register(page, teen);
  await becomeTeenager(page, guardian.email);
  const mail = await (await page.request.get(`/api/e2e/mail?to=${encodeURIComponent(guardian.email)}`)).json();
  const code = /autorizar\?codigo=([A-Za-z0-9_-]+)/.exec(mail.text)?.[1];
  await page.context().clearCookies();
  await skipOpening(page);
  await page.goto(`/autorizar?codigo=${code}`);
  await expect(page.getByRole("link", { name: "Entrar para autorizar" })).toBeVisible();
  await page.getByRole("link", { name: "Entrar para autorizar" }).click();
  await expect(page).toHaveURL(/\/entrar\?voltar=/);
  await logIn(page, teen);
  await expect(page.getByText("Este link é para o seu responsável.")).toBeVisible();
});
