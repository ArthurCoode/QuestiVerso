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
