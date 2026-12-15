import { expect, test, type Page } from "@playwright/test";
import { createQuest, newAccount, register } from "./helpers";

async function openWormholeSlide(page: Page) {
  await page.getByRole("group", { name: "Níveis de profundidade" }).getByRole("button", { name: "Buracos de minhoca" }).click();
  await expect(page.locator("article[data-quest]")).toHaveAttribute("data-slide", "5");
  return page.getByRole("region", { name: "Buracos de minhoca" });
}

test("people open a wormhole, jump through it and see the path they took", async ({ page }) => {
  const account = newAccount("Autora");
  await register(page, account);
  const marker = account.username;
  const vacuumTitle = `O que é o vácuo quântico ${marker}?`;
  const vacuum = await createQuest(page, vacuumTitle);
  const zeroTitle = `Como 0 pode ser nada ${marker}?`;
  const zero = await createQuest(page, zeroTitle);

  const slide = await openWormholeSlide(page);
  await expect(slide.getByRole("heading", { name: "Nenhum buraco de minhoca aberto ainda." })).toBeVisible();
  await slide.getByRole("button", { name: "Abrir buraco de minhoca" }).click();

  const sheet = page.getByRole("dialog", { name: "Buracos de minhoca" });
  await sheet.getByLabel("Buscar uma quest").fill(`vácuo quântico ${marker}`);
  await sheet.getByRole("button", { name: vacuumTitle }).click();
  await expect(sheet.getByRole("button", { name: zeroTitle })).toHaveCount(0);
  await sheet.getByText("Antes, entenda").click();
  await sheet.getByRole("form", { name: "Abrir buraco de minhoca" }).getByRole("button", { name: "Abrir buraco de minhoca" }).click();
  await expect(sheet.getByText("Buraco de minhoca aberto.")).toBeVisible();
  await expect(sheet.getByRole("region", { name: "Para onde leva" })).toContainText(vacuumTitle);

  await sheet.getByLabel("Buscar uma quest").fill(`vácuo quântico ${marker}`);
  await expect(sheet.getByText("Nenhuma quest encontrada para ligar.")).toBeVisible();
  await sheet.getByRole("button", { name: "Fechar buracos de minhoca" }).click();
  await expect(sheet).toBeHidden();

  const door = slide.getByRole("list", { name: "Para onde ir" }).getByRole("link", { name: new RegExp(vacuumTitle.replace("?", "\\?")) });
  await expect(door).toContainText("Antes, entenda");
  await door.click();
  await expect(page).toHaveURL(vacuum);
  await expect(page.getByRole("heading", { level: 1, name: vacuumTitle })).toBeVisible();
  await expect(page.getByText(`Veio de ${zeroTitle}`)).toBeVisible();

  const there = await openWormholeSlide(page);
  await expect(there.getByRole("navigation", { name: "Seu caminho" })).toContainText(zeroTitle);
  await expect(there.getByRole("list", { name: "Para onde ir" }).getByRole("link", { name: new RegExp(zeroTitle.replace("?", "\\?")) })).toContainText("Ajuda a entender");

  await there.getByRole("button", { name: "Abrir buraco de minhoca" }).click();
  await sheet.getByRole("button", { name: `Remover a ligação com ${zeroTitle}` }).click();
  await expect(sheet.getByText("Ligação removida.")).toBeVisible();
  await expect(sheet.getByText("Nenhuma ligação chegando aqui.")).toBeVisible();

  await page.goto(zero);
  const back = await openWormholeSlide(page);
  await expect(back.getByRole("heading", { name: "Nenhum buraco de minhoca aberto ainda." })).toBeVisible();
});

test("a question born from another one is linked to it", async ({ page }) => {
  const account = newAccount("Autora");
  await register(page, account);
  const originTitle = `Como a matéria surge do nada ${account.username}?`;
  const origin = await createQuest(page, originTitle);

  const slide = await openWormholeSlide(page);
  await slide.getByRole("link", { name: "Fazer uma pergunta que nasce desta" }).click();
  await expect(page.getByText(`Nasce de ${originTitle}`)).toBeVisible();
  const childTitle = `De onde vem a energia do vácuo ${account.username}?`;
  await page.getByLabel("Pergunta").fill(childTitle);
  await page.getByRole("radio", { name: "Fronteira" }).check();
  await page.getByRole("checkbox", { name: "Universo" }).check();
  await page.getByRole("button", { name: "Publicar quest" }).click();

  await expect(page.getByRole("heading", { level: 1, name: childTitle })).toBeVisible();
  await expect(page.getByText(`Veio de ${originTitle}`)).toBeVisible();
  await page.getByRole("region", { name: "Capa" }).getByRole("link", { name: originTitle }).click();
  await expect(page).toHaveURL(origin);
  const back = await openWormholeSlide(page);
  await expect(back.getByRole("list", { name: "Para onde ir" }).getByRole("link", { name: new RegExp(childTitle.replace("?", "\\?")) })).toContainText("Leva a");
});

test("visitors see the wormholes and are asked to log in to open one", async ({ page, browser }) => {
  await register(page, newAccount("Autora"));
  const path = await createQuest(page, "Uma pergunta aberta para visitantes?");

  const visitor = await browser.newPage();
  await visitor.goto(path);
  const slide = await openWormholeSlide(visitor);
  await slide.getByRole("link", { name: "Entrar para abrir um caminho" }).click();
  await expect(visitor).toHaveURL(/\/entrar\?voltar=/);
  await visitor.close();
});
