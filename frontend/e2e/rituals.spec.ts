import { expect, test } from "@playwright/test";
import { createQuest, newAccount, register } from "./helpers";

test("moderators pick the question of the day and everyone sees it on the feed and in the archive", async ({ page, browser }, info) => {
  test.skip(info.project.name !== "desktop", "there is a single question per day, so one device runs this");
  const admin = newAccount("Ana Rituais");
  await register(page, admin);
  const title = `Por que lembramos do passado e não do futuro ${admin.username}?`;
  const path = await createQuest(page, title);
  await page.evaluate(async () => {
    const { headerName, token } = await (await fetch("/api/auth/csrf")).json();
    await fetch("/api/e2e/me/admin", { method: "PUT", headers: { [headerName]: token } });
  });

  await page.goto("/moderacao");
  await page.getByRole("button", { name: "Pergunta do dia" }).click();
  const days = page.getByRole("list", { name: "Próximos dias" });
  await expect(days.getByRole("listitem")).toHaveCount(7);
  const today = days.getByRole("listitem").first();
  await expect(today).toContainText("Sorteio automático");
  await today.getByRole("textbox").fill("isso não é um link");
  await today.getByRole("button", { name: "Escolher" }).click();
  await expect(today.getByRole("alert")).toHaveText("Cole o link ou o código da quest");
  await today.getByRole("textbox").fill(`http://localhost:3100${path}`);
  await today.getByRole("button", { name: "Escolher" }).click();
  await expect(page.getByRole("status")).toContainText("escolhida");
  await expect(today).toContainText(title);
  await expect(today).toContainText("Escolhida pela moderação");

  const visitor = await (await browser.newContext({ ...info.project.use })).newPage();
  await visitor.context().addCookies([{ name: "qv_abertura", value: "1", url: info.project.use.baseURL! }]);
  await visitor.goto("/");
  const daily = visitor.getByRole("region", { name: title });
  await expect(daily).toContainText("Pergunta do dia");
  await expect(daily).toContainText("Escolhida pela moderação");
  await daily.getByRole("link", { name: "Pensar nesta pergunta" }).click();
  await expect(visitor.getByRole("heading", { level: 1, name: title })).toBeVisible();

  await visitor.goto("/rituais");
  await expect(visitor.getByRole("heading", { level: 1, name: "Rituais" })).toBeVisible();
  await expect(visitor.getByRole("region", { name: title })).toBeVisible();
  await visitor.getByRole("link", { name: "Mais pensadas da semana" }).click();
  await expect(visitor).toHaveURL(/aba=semana/);
  await visitor.context().close();

  await page.goto("/moderacao");
  await page.getByRole("button", { name: "Pergunta do dia" }).click();
  await page.getByRole("list", { name: "Próximos dias" }).getByRole("listitem").first().getByRole("button", { name: "Voltar ao sorteio" }).click();
  await expect(page.getByRole("status")).toContainText("volta para o sorteio");
});
