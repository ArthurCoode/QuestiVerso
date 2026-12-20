import { expect, test } from "@playwright/test";
import { createQuest, newAccount, register } from "./helpers";

test("a private profile shows its quests only to people it accepts", async ({ page, browser }) => {
  const ana = newAccount("Ana");
  await register(page, ana);
  const title = `Um segredo cabe numa pergunta ${ana.username}?`;
  const questPath = await createQuest(page, title);

  await page.goto("/configuracoes");
  const privacy = page.getByRole("region", { name: "Quem vê seu perfil" });
  await privacy.getByRole("switch", { name: "Perfil privado" }).check();
  await expect(privacy.getByText("Perfil privado. Novos seguidores precisam da sua aprovação.")).toBeVisible();

  const biaPage = await browser.newPage();
  const bia = newAccount("Bia");
  await register(biaPage, bia);
  await biaPage.goto(questPath);
  await expect(biaPage.getByRole("heading", { level: 1, name: "Quest de um perfil privado" })).toBeVisible();

  await biaPage.goto(`/u/${ana.username}`);
  await expect(biaPage.getByText("Este perfil é privado.")).toBeVisible();
  await expect(biaPage.locator("article[data-quest]")).toHaveCount(0);
  await biaPage.getByRole("button", { name: `Seguir ${ana.name}` }).click();
  await expect(biaPage.getByRole("button", { name: `Cancelar pedido para seguir ${ana.name}` })).toHaveText("Solicitado");

  await page.goto(`/u/${ana.username}`);
  await page.getByRole("link", { name: "Pedidos para seguir (1)" }).click();
  await expect(page).toHaveURL("/pedidos");
  await page.getByRole("button", { name: `Aceitar ${bia.name}` }).click();
  await expect(page.getByText(`${bia.name} agora segue você.`)).toBeVisible();

  await biaPage.goto(questPath);
  await expect(biaPage.getByRole("heading", { level: 1, name: title })).toBeVisible();
  await biaPage.goto("/notificacoes");
  await expect(biaPage.getByText("aceitou seu pedido para seguir")).toBeVisible();
  await biaPage.close();
});
