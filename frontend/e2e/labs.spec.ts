import { expect, test, type Page } from "@playwright/test";
import { createQuest, newAccount, register, skipOpening } from "./helpers";

function board(page: Page) {
  return page.getByRole("region", { name: "Quadro do laboratório" });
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

test("people think together on a live board and watch it again as a replay", async ({ page, browser }) => {
  const ana = newAccount("Ana");
  await register(page, ana);
  await createQuest(page, `Por que o gelo boia ${ana.username}?`);
  const path = await openLab(page, "Densidade da água");

  const biaPage = await browser.newPage();
  await register(biaPage, newAccount("Bia"));
  await biaPage.goto(path);
  await expect(biaPage.getByRole("toolbar", { name: "Ferramentas do quadro" })).toBeVisible();
  await expect(page.getByRole("list", { name: "Quem está no laboratório" }).getByRole("listitem")).toHaveCount(2);

  await page.getByRole("button", { name: "Nova nota" }).click();
  await expect(board(page).getByLabel("Texto da nota")).toBeFocused();
  await page.keyboard.type("O gelo é menos denso que a água.");
  await expect(board(page).getByRole("article", { name: /^Nota/ })).toHaveCount(1);
  await expect(board(page).getByLabel("Texto da nota")).toHaveValue("O gelo é menos denso que a água.");
  await expect(board(biaPage).getByLabel("Texto da nota")).toHaveValue("O gelo é menos denso que a água.");

  await biaPage.getByRole("button", { name: "Nova fórmula" }).click();
  await expect(board(biaPage).getByLabel("Fórmula em LaTeX")).toBeFocused();
  await biaPage.keyboard.type("E = mc^2");
  await expect(board(biaPage).getByLabel("Fórmula em LaTeX")).toHaveValue("E = mc^2");
  await expect(board(page).getByRole("article", { name: /Fórmula de Bia/ })).toBeVisible();

  const visitor = await browser.newPage();
  await visitor.goto(path);
  await expect(visitor.getByText("Você está assistindo.")).toBeVisible();
  await expect(board(visitor).getByText("O gelo é menos denso que a água.")).toBeVisible();
  await expect(visitor.getByRole("toolbar", { name: "Ferramentas do quadro" })).toHaveCount(0);

  await page.getByRole("button", { name: "Encerrar" }).click();
  await page.getByRole("alertdialog").getByRole("button", { name: "Encerrar" }).click();
  await expect(page.getByText("Replay", { exact: true })).toBeVisible();
  await expect(biaPage.getByText("Replay", { exact: true })).toBeVisible();
  await expect(visitor.getByText("Replay", { exact: true })).toBeVisible();

  const replay = page.getByRole("region", { name: "Quadro do replay" });
  await expect(replay.getByText("O gelo é menos denso que a água.")).toBeVisible();
  await page.getByRole("slider", { name: "Momento do replay" }).fill("0");
  await expect(replay.getByRole("article")).toHaveCount(1);
  await page.getByRole("button", { name: "4x" }).click();
  await page.getByRole("button", { name: "Assistir" }).click();
  await expect(replay.getByRole("article")).toHaveCount(2);
  await expect(page.getByRole("list", { name: "Quem participou" })).toContainText("Bia");

  await biaPage.getByRole("button", { name: "Continuar daqui" }).click();
  await expect(biaPage).not.toHaveURL(path);
  await expect(biaPage.getByText("Ao vivo", { exact: true })).toBeVisible();
  await expect(board(biaPage).getByLabel("Texto da nota")).toHaveValue("O gelo é menos denso que a água.");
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

test("people draw on the board with the pen", async ({ page, browser }, info) => {
  test.skip(info.project.name === "mobile", "O desenho com mouse é conferido no computador");
  const ana = newAccount("Duda");
  await register(page, ana);
  await createQuest(page, `Como desenhar uma órbita ${ana.username}?`);
  const path = await openLab(page, "Órbitas");

  const watcher = await browser.newPage();
  await watcher.goto(path);
  await expect(watcher.getByText("Você está assistindo.")).toBeVisible();

  await page.getByRole("button", { name: "Caneta" }).click();
  const box = await board(page).locator("svg").first().boundingBox();
  if (!box) {
    throw new Error("board not visible");
  }
  await page.mouse.move(box.x + 100, box.y + 100);
  await page.mouse.down();
  for (let step = 1; step <= 10; step++) {
    await page.mouse.move(box.x + 100 + step * 20, box.y + 100 + step * 8);
  }
  await page.mouse.up();
  await expect(board(watcher).locator("svg[viewBox='0 0 1600 1000'] path")).toHaveCount(1);

  await page.getByRole("button", { name: "Desfazer" }).click();
  await expect(board(watcher).locator("svg[viewBox='0 0 1600 1000'] path")).toHaveCount(0);
  await watcher.close();
});
