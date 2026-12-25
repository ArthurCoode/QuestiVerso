import { expect, test } from "@playwright/test";
import { answer, createQuest, newAccount, register } from "./helpers";

test("the bell shows answers and new followers, then clears", async ({ page, browser }, info) => {
  const ana = newAccount("Ana Avisos");
  const bia = newAccount("Bia Avisos");
  await register(page, ana);
  const title = `Por que o tempo só anda para frente ${Date.now()}?`;
  const quest = await createQuest(page, title);

  const other = await (await browser.newContext({ ...info.project.use })).newPage();
  await register(other, bia);
  await other.goto(quest);
  await answer(other, "Por causa da entropia, que só cresce.");
  await other.goto(`/u/${ana.username}`);
  await other.getByRole("button", { name: `Seguir ${ana.name}` }).click();
  await expect(other.getByRole("button", { name: `Seguindo ${ana.name}` })).toBeVisible();
  await other.context().close();

  await page.goto("/");
  const bell = page.getByRole("link", { name: "Avisos, 2 novos" });
  await expect(bell).toBeVisible();
  await bell.click();

  await expect(page.getByRole("heading", { level: 1, name: "Avisos" })).toBeVisible();
  const list = page.getByRole("list", { name: "Avisos" });
  await expect(list.getByRole("listitem")).toHaveCount(2);
  await expect(list.getByRole("listitem").first()).toContainText("Bia Avisos começou a seguir você");
  await expect(list.getByRole("listitem").nth(1)).toContainText(`Bia Avisos respondeu sua quest “${title}”`);
  await expect(list.getByRole("link", { name: /respondeu sua quest/ })).toHaveAttribute("href", quest);
  await expect(page.getByRole("link", { name: "Avisos", exact: true })).toBeVisible();

  await page.goto("/configuracoes#avisos");
  const followers = page.getByRole("switch", { name: "Novos seguidores" });
  await expect(followers).toBeChecked();
  await followers.uncheck();
  await expect(page.getByText("Preferências salvas.")).toBeVisible();
  await page.reload();
  await expect(page.getByRole("switch", { name: "Novos seguidores" })).not.toBeChecked();
});

test("admins add and remove moderators from the team tab", async ({ page, browser }, info) => {
  const admin = newAccount("Admin");
  const bia = newAccount("Bia Equipe");
  const other = await (await browser.newContext({ ...info.project.use })).newPage();
  await register(other, bia);
  await other.context().close();

  await register(page, admin);
  await page.evaluate(async () => {
    const { headerName, token } = await (await fetch("/api/auth/csrf")).json();
    await fetch("/api/e2e/me/admin", { method: "PUT", headers: { [headerName]: token } });
  });
  await page.goto("/moderacao");
  await page.getByRole("button", { name: "Equipe" }).click();
  await page.getByLabel("Adicionar à moderação").fill(`@${bia.username}`);
  await page.getByRole("button", { name: "Adicionar", exact: true }).click();
  await expect(page.getByRole("status")).toHaveText(`@${bia.username} agora faz parte da moderação`);

  const team = page.getByRole("list", { name: "Equipe de moderação" });
  const row = team.getByRole("listitem").filter({ hasText: `@${bia.username}` });
  await expect(row).toBeVisible();
  await expect(team.getByRole("listitem").filter({ hasText: `@${admin.username}` })).toContainText("Administração");
  await row.getByRole("button", { name: "Tirar da moderação" }).click();
  await expect(page.getByRole("status")).toHaveText(`@${bia.username} saiu da moderação`);
  await expect(team.getByRole("listitem").filter({ hasText: `@${bia.username}` })).toHaveCount(0);
});

test("admins see the site switches in the team tab", async ({ page }) => {
  await register(page, newAccount("Admin Chaves"));
  await page.evaluate(async () => {
    const { headerName, token } = await (await fetch("/api/auth/csrf")).json();
    await fetch("/api/e2e/me/admin", { method: "PUT", headers: { [headerName]: token } });
  });
  await page.goto("/moderacao");
  await page.getByRole("button", { name: "Equipe" }).click();
  const switches = page.getByRole("region", { name: "Interruptores do site" });
  for (const name of ["Laboratórios ao vivo", "Cadastro aberto", "Vídeos"]) {
    await expect(switches.getByRole("switch", { name })).toHaveAttribute("aria-checked", "true");
  }
  await expect(switches.getByRole("switch", { name: "Revisar toda mídia antes de aparecer" })).toHaveAttribute("aria-checked", "false");

  let sent: unknown = null;
  await page.route("**/api/mod/settings/registration", async (route) => {
    sent = route.request().postDataJSON();
    await route.fulfill({ status: 200, contentType: "application/json", body: "[]" });
  });
  await switches.getByRole("switch", { name: "Cadastro aberto" }).click();
  await expect(page.getByRole("status")).toHaveText("Cadastro aberto: desligado");
  expect(sent).toEqual({ enabled: false });
});
