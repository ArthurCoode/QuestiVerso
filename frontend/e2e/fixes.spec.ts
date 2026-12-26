import { expect, test } from "@playwright/test";
import { answer, createQuest, newAccount, register } from "./helpers";

test("a profile card shows how deep its quest already goes", async ({ page }) => {
  const account = newAccount("Ana");
  await register(page, account);
  const title = `Como a matéria surge do nada ${account.username}?`;
  await createQuest(page, title);
  await answer(page, "Flutuações quânticas emprestam energia por um instante.");

  await page.goto(`/u/${account.username}`);
  const card = page.locator("article[data-quest]").filter({ hasText: title });
  await expect(card.getByText("1 de 4 níveis respondidos")).toBeVisible();
  await expect(card.getByRole("button", { name: "Ver 1 resposta" })).toBeVisible();
  await expect(card.getByText("Responder primeiro")).toHaveCount(0);
});

test("form errors go away as soon as the field is fixed", async ({ page }) => {
  await register(page, newAccount("Bia"));
  await createQuest(page, "Por que o gelo boia na água?");
  await page.getByRole("button", { name: /^Responder (na|no) / }).click();
  await page.getByRole("button", { name: "Publicar resposta" }).click();
  const field = page.getByLabel("Sua resposta");
  await expect(page.getByText("Escreva pelo menos 20 caracteres")).toHaveCount(1);
  await expect(field).toHaveAttribute("aria-invalid", "true");
  await expect(field).toBeFocused();

  await field.fill("Porque a água se expande ao congelar.");
  await expect(page.getByText("Escreva pelo menos 20 caracteres")).toHaveCount(0);
  await expect(page.getByText("Confira os campos informados")).toHaveCount(0);
  await expect(field).not.toHaveAttribute("aria-invalid", "true");
});

test("the type and area pickers show every option", async ({ page }) => {
  await register(page, newAccount("Caio"));
  await page.goto("/nova");
  await page.getByRole("button", { name: "Escolher áreas" }).click();
  const last = page.getByRole("dialog", { name: /Áreas/ }).locator("label").filter({ hasText: "Universo" });
  await last.scrollIntoViewIfNeeded();
  await expect(last).toBeInViewport({ ratio: 1 });
  await page.keyboard.press("Escape");

  await page.getByRole("button", { name: "Escolher tipo" }).click();
  const lastType = page.getByRole("dialog", { name: "Que tipo de pergunta?" }).locator("label").filter({ hasText: "Fronteira" });
  await lastType.scrollIntoViewIfNeeded();
  await expect(lastType).toBeInViewport({ ratio: 1 });
});

test("explore shows the chosen area and ignores unknown ones", async ({ page }) => {
  await page.goto("/explorar?area=universo");
  const chosen = page.getByRole("navigation", { name: "Áreas" }).getByRole("link", { name: "Universo" });
  await expect(chosen).toHaveAttribute("aria-current", "page");
  await expect(chosen).toBeInViewport({ ratio: 1 });

  await page.goto("/explorar?area=area-que-nao-existe");
  await expect(page).toHaveURL(/\/explorar$/);
  await expect(page.getByRole("navigation", { name: "Áreas" }).getByRole("link", { name: "Tudo" })).toHaveAttribute("aria-current", "page");
});

test("forms keep their size while typing and the feed stops at its end", async ({ page, browser }, info) => {
  await register(page, newAccount("Lia"));
  await createQuest(page, "Por que o mar é salgado e os rios não?");
  await page.getByRole("button", { name: "Responder na Superfície" }).click();
  const level = await page.getByLabel("Nível", { exact: true }).boundingBox();
  const angle = await page.getByLabel("Ângulo", { exact: true }).boundingBox();
  expect(Math.round(angle?.height ?? 0)).toBe(Math.round(level?.height ?? -1));
  expect(Math.round(angle?.y ?? 0)).toBe(Math.round(level?.y ?? -1));

  const raw = await browser.newContext({ ...info.project.use, storageState: await page.context().storageState(), javaScriptEnabled: false });
  const served = await raw.newPage();
  await served.goto("/nova");
  const fromServer = (await served.getByRole("button", { name: "Escolher tipo" }).boundingBox())?.y;
  await raw.close();

  await page.goto("/nova");
  const type = page.getByRole("button", { name: "Escolher tipo" });
  await page.getByRole("button", { name: /contexto/i }).first().click();
  await expect(type).toBeVisible();
  expect((await type.boundingBox())?.y).toBe(fromServer);
  await page.getByLabel("Pergunta", { exact: true }).pressSequentially("Por que");
  expect((await type.boundingBox())?.y).toBe(fromServer);
  const before = (await type.boundingBox())?.y;
  await page.getByLabel("Contexto (opcional)").pressSequentially("a");
  expect((await type.boundingBox())?.y).toBe(before);
  await page.getByRole("button", { name: "Cancelar" }).click();
  await page.getByRole("alertdialog").getByRole("button", { name: "Descartar" }).click();

  await page.goto("/");
  const end = page.getByRole("heading", { name: "Você chegou ao fim." });
  const bottom = page.getByText("Carregando mais quests...").or(end);
  await expect(async () => {
    await bottom.scrollIntoViewIfNeeded();
    await expect(end).toBeAttached({ timeout: 300 });
  }).toPass({ intervals: [100], timeout: 30_000 });
  const blank = await page.evaluate(async () => {
    const end = [...document.querySelectorAll("h2")].find((element) => element.textContent?.includes("Você chegou ao fim"))?.parentElement;
    const scroller = [...document.querySelectorAll("*")].find((element) => ["auto", "scroll"].includes(getComputedStyle(element).overflowY) && element.contains(end ?? null));
    if (!end || !scroller) {
      return -100;
    }
    scroller.scrollTo({ top: scroller.scrollHeight, behavior: "instant" });
    await new Promise((done) => requestAnimationFrame(() => requestAnimationFrame(done)));
    return scroller.getBoundingClientRect().bottom - end.getBoundingClientRect().bottom;
  });
  expect(blank).toBeGreaterThan(-2);
  expect(blank).toBeLessThan(8);
});
