import { expect, test, type Page } from "@playwright/test";
import { createQuest, newAccount, register, skipOpening } from "./helpers";

function chat(page: Page) {
  return page.getByRole("region", { name: "Conversa do laboratório" });
}

function message(page: Page, name: string) {
  return chat(page).getByRole("article", { name: `Mensagem de ${name}` });
}

async function say(page: Page, text: string) {
  await page.getByRole("textbox", { name: "Mensagem" }).fill(text);
  await page.keyboard.press("Enter");
}

async function openLab(page: Page, title: string): Promise<string> {
  await page.getByRole("button", { name: "Laboratórios" }).click();
  const sheet = page.getByRole("dialog", { name: "Laboratórios" });
  await sheet.getByText("Debater", { exact: true }).click();
  await sheet.getByLabel("Título (opcional)").fill(title);
  await sheet.getByRole("button", { name: "Abrir laboratório" }).click();
  await expect(page).toHaveURL(/\/lab\/[0-9a-f-]+$/);
  await expect(page.getByRole("heading", { level: 1, name: title })).toBeVisible();
  await expect(page.getByText("Ao vivo", { exact: true })).toBeVisible();
  return new URL(page.url()).pathname;
}

test("people talk in a live lab and watch the conversation again as a replay", async ({ page, browser }) => {
  const ana = newAccount("Ana");
  await register(page, ana);
  await createQuest(page, `Por que o gelo boia ${ana.username}?`);
  const path = await openLab(page, "Densidade da água");

  const biaPage = await browser.newPage();
  await register(biaPage, newAccount("Bia"));
  await biaPage.goto(path);
  await expect(biaPage.getByRole("textbox", { name: "Mensagem" })).toBeVisible();
  await expect(page.getByRole("list", { name: "Quem está no laboratório" }).getByRole("listitem")).toHaveCount(2);

  await page.getByRole("textbox", { name: "Mensagem" }).pressSequentially("O gelo é menos denso");
  await expect(chat(biaPage).getByText("Ana está digitando…")).toBeVisible();
  await page.getByRole("textbox", { name: "Mensagem" }).fill("O gelo é menos denso que a água.");
  await page.keyboard.press("Enter");
  await expect(page.getByRole("textbox", { name: "Mensagem" })).toHaveValue("");
  await expect(message(biaPage, "Ana")).toContainText("O gelo é menos denso que a água.");
  await expect(chat(biaPage).getByText("Ana está digitando…")).toHaveCount(0);

  await message(biaPage, "Ana").getByRole("button", { name: "Responder" }).click();
  await expect(biaPage.getByText(/Respondendo a Ana/)).toBeVisible();
  await say(biaPage, "Por isso a densidade cai: $\\rho_{gelo} < \\rho_{água}$");
  await expect(message(page, "Bia")).toContainText("Ana: O gelo é menos denso que a água.");
  await expect(message(page, "Bia").locator(".katex")).toHaveCount(1);

  await message(biaPage, "Ana").getByRole("button", { name: /Me fez pensar/ }).click();
  await expect(message(page, "Ana").getByLabel("1 pessoa pensou")).toBeVisible();
  await message(page, "Bia").getByRole("button", { name: "Fixar" }).click();
  await expect(chat(biaPage).getByText("Fixada")).toBeVisible();
  await expect(message(biaPage, "Ana").getByRole("button", { name: "Fixar" })).toHaveCount(0);

  const visitor = await browser.newPage();
  await visitor.goto(path);
  await expect(visitor.getByText("Você está assistindo.")).toBeVisible();
  await expect(message(visitor, "Ana")).toContainText("O gelo é menos denso que a água.");
  await expect(visitor.getByRole("textbox", { name: "Mensagem" })).toHaveCount(0);
  await expect(message(visitor, "Ana").getByRole("button", { name: "Responder" })).toHaveCount(0);

  await page.getByRole("button", { name: "Encerrar" }).click();
  await page.getByRole("alertdialog").getByRole("button", { name: "Encerrar" }).click();
  await expect(page.getByText("Replay", { exact: true })).toBeVisible();
  await expect(biaPage.getByText("Replay", { exact: true })).toBeVisible();
  await expect(visitor.getByText("Replay", { exact: true })).toBeVisible();

  const replay = page.getByRole("region", { name: "Conversa do replay" });
  await expect(replay.getByRole("article", { name: "Mensagem de Ana" })).toContainText("O gelo é menos denso que a água.");
  await page.getByRole("slider", { name: "Momento do replay" }).fill("0");
  await expect(replay.getByRole("article")).toHaveCount(1);
  await page.getByRole("button", { name: "4x" }).click();
  await page.getByRole("button", { name: "Assistir" }).click();
  await expect(replay.getByRole("article")).toHaveCount(2);
  await expect(page.getByRole("list", { name: "Quem participou" })).toContainText("Bia");

  await biaPage.getByRole("button", { name: "Continuar daqui" }).click();
  await expect(biaPage).not.toHaveURL(path);
  await expect(biaPage.getByText("Ao vivo", { exact: true })).toBeVisible();
  await expect(message(biaPage, "Ana")).toContainText("O gelo é menos denso que a água.");
  await biaPage.close();
  await visitor.close();
});

test("live labs show up on the home and visitors are asked to log in to open one", async ({ page, browser }) => {
  const ana = newAccount("Caio");
  await register(page, ana);
  await createQuest(page, `O que é o vácuo ${ana.username}?`);
  const path = await openLab(page, `Vácuo ${ana.username}`);

  const visitor = await browser.newPage();
  await skipOpening(visitor);
  await visitor.goto("/");
  const strip = visitor.getByRole("navigation", { name: "Laboratórios ao vivo agora" });
  await strip.getByRole("link", { name: new RegExp(`Vácuo ${ana.username}`) }).click();
  await expect(visitor).toHaveURL(path);
  await visitor.getByRole("link", { name: "Entre" }).click();
  await expect(visitor).toHaveURL(/\/entrar\?voltar=/);
  await visitor.close();
});

test("people turn their own message into an answer and delete what they wrote", async ({ page }) => {
  const ana = newAccount("Duda");
  await register(page, ana);
  const question = `Como funciona uma órbita ${ana.username}?`;
  await createQuest(page, question);
  await openLab(page, "Órbitas");

  await say(page, "A órbita é uma queda livre que nunca acerta o chão.");
  await say(page, "mensagem errada");
  await expect(chat(page).getByRole("article")).toHaveCount(2);
  await chat(page).getByRole("article").filter({ hasText: "mensagem errada" }).getByRole("button", { name: "Apagar" }).click();
  await expect(chat(page).getByRole("article")).toHaveCount(1);

  await message(page, "Duda").getByRole("link", { name: "Virar resposta" }).click();
  await expect(page.getByRole("heading", { level: 1, name: question })).toBeVisible();
  await expect(page.getByLabel("Sua resposta")).toHaveValue("A órbita é uma queda livre que nunca acerta o chão.");
  await expect(page).not.toHaveURL(/rascunho=/);
});
