import { expect, test } from "@playwright/test";

test.use({ storageState: { cookies: [], origins: [] } });

test("the opening plays once per session, can be skipped and lands on the feed", async ({ page }) => {
  await page.goto("/explorar");
  await expect(page.locator("[data-opening]")).toHaveCount(0);

  await page.goto("/");
  const skip = page.getByRole("button", { name: "Pular abertura" });
  await expect(skip).toBeVisible();
  await skip.click();
  await expect(page.locator("[data-opening]")).toHaveCount(0, { timeout: 5000 });
  await expect(page.getByRole("navigation", { name: "Feeds" })).toBeVisible();
  const cookies = await page.context().cookies();
  expect(cookies.find((cookie) => cookie.name === "qv_abertura")?.expires).toBe(-1);

  await page.reload();
  await expect(page.getByRole("navigation", { name: "Feeds" })).toBeVisible();
  await expect(page.locator("[data-opening]")).toHaveCount(0);
});

test("the opening finishes by itself with reduced motion", async ({ page }) => {
  await page.emulateMedia({ reducedMotion: "reduce" });
  await page.goto("/");
  await expect(page.locator("[data-opening]")).toHaveCount(1);
  await expect(page.locator("[data-opening]")).toHaveCount(0, { timeout: 5000 });
  await expect(page.getByRole("navigation", { name: "Feeds" })).toBeVisible();
});
