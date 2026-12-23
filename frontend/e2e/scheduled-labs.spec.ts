import { expect, test } from "@playwright/test";
import { createQuest, newAccount, register } from "./helpers";

function brasilia(date: Date): string {
  const shifted = new Date(date.getTime() - 3 * 3_600_000);
  return shifted.toISOString().slice(0, 16);
}

test("a scheduled lab tells followers, takes reminders and opens when the host is ready", async ({ page, browser }, info) => {
  const ana = newAccount("Ana Agenda");
  const bia = newAccount("Bia Agenda");
  await register(page, ana);
  await createQuest(page, `O acaso existe ${ana.username}?`);

  const other = await (await browser.newContext({ ...info.project.use })).newPage();
  await register(other, bia);
  await other.goto(`/u/${ana.username}`);
  await other.getByRole("button", { name: `Seguir ${ana.name}` }).click();
  await expect(other.getByRole("button", { name: `Seguindo ${ana.name}` })).toBeVisible();

  await page.getByRole("button", { name: "Laboratórios" }).click();
  const sheet = page.getByRole("dialog", { name: "Laboratórios" });
  await sheet.getByLabel("Título (opcional)").fill(`Acaso ${ana.username}`);
  await sheet.getByText("Agendar", { exact: true }).click();
  await sheet.getByRole("button", { name: "Agendar laboratório" }).click();
  await expect(sheet.getByText("Escolha o dia e a hora")).toBeVisible();
  await sheet.getByLabel("Dia e hora").fill(brasilia(new Date(Date.now() + 2.5 * 86_400_000)));
  await sheet.getByRole("button", { name: "Agendar laboratório" }).click();

  await expect(page).toHaveURL(/\/lab\/[0-9a-f-]+$/);
  const path = new URL(page.url()).pathname;
  await expect(page.getByText("Agendado", { exact: true })).toBeVisible();
  await expect(page.getByText("Começa em 2 dias")).toBeVisible();
  await expect(page.getByRole("button", { name: "Adicionar à agenda" })).toBeVisible();

  await other.goto("/notificacoes");
  await expect(other.getByRole("list", { name: "Avisos" })).toContainText(`${ana.name} agendou um laboratório sobre`);
  await other.goto("/salas");
  await expect(other.getByRole("heading", { name: "Agendados" })).toBeVisible();
  await other.getByRole("link", { name: new RegExp(`Acaso ${ana.username}`) }).first().click();
  await other.getByRole("button", { name: "Me avise quando começar" }).click();
  await expect(other.getByRole("button", { name: "Você será avisado" })).toHaveAttribute("aria-pressed", "true");
  await expect(other.getByText("1 pessoa pediu para ser avisada")).toBeVisible();

  await page.getByRole("button", { name: "Abrir a sala agora" }).click();
  await expect(page.getByText("Ao vivo", { exact: true })).toBeVisible();
  await expect(page.getByRole("toolbar", { name: "Ferramentas do quadro" })).toBeVisible();

  await other.goto("/notificacoes");
  await expect(other.getByRole("list", { name: "Avisos" }).getByRole("listitem").first()).toContainText(`${ana.name} abriu um laboratório ao vivo sobre`);
  await other.goto(path);
  await expect(other.getByRole("toolbar", { name: "Ferramentas do quadro" })).toBeVisible();
  await other.context().close();
});
