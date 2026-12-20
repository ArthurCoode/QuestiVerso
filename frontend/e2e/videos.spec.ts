import { execFileSync } from "node:child_process";
import { mkdtempSync, readFileSync, rmSync } from "node:fs";
import { tmpdir } from "node:os";
import { join } from "node:path";
import { expect, test } from "@playwright/test";
import { chooseAreas, chooseType, newAccount, register } from "./helpers";

function sampleVideo(): Buffer | null {
  const folder = mkdtempSync(join(tmpdir(), "qv-video-"));
  const file = join(folder, "amostra.mp4");
  try {
    execFileSync("ffmpeg", ["-y", "-f", "lavfi", "-i", "testsrc=size=640x360:rate=24:duration=2", "-c:v", "libx264", "-preset", "ultrafast", "-pix_fmt", "yuv420p", file], {
      stdio: "ignore",
    });
    return readFileSync(file);
  } catch {
    return null;
  } finally {
    rmSync(folder, { recursive: true, force: true });
  }
}

test("a quest carries a short video that plays only when someone asks", async ({ page, browser }, testInfo) => {
  test.skip(testInfo.project.name !== "desktop", "Converting video once is enough");
  const video = sampleVideo();
  test.skip(video === null, "ffmpeg is needed to make the sample video");

  const account = newAccount("Ana");
  await register(page, account);
  const title = `O que acontece neste vídeo ${account.username}?`;
  await page.goto("/nova");
  await page.getByLabel("Pergunta", { exact: true }).fill(title);
  await page.getByLabel("Adicionar vídeo").setInputFiles({ name: "texto.txt", mimeType: "text/plain", buffer: Buffer.from("oi") });
  await expect(page.getByRole("alert").filter({ hasText: "Use um vídeo MP4, WebM ou MOV." })).toBeVisible();

  await page.getByLabel("Adicionar vídeo").setInputFiles({ name: "amostra.mp4", mimeType: "video/mp4", buffer: video! });
  const play = page.getByRole("button", { name: /^Assistir ao vídeo \(0:02\)/ });
  await expect(play).toBeVisible({ timeout: 60_000 });
  await page.getByLabel("Adicionar legenda").setInputFiles({
    name: "legenda.srt",
    mimeType: "application/x-subrip",
    buffer: Buffer.from("1\n00:00:00,000 --> 00:00:01,500\nOlá, mundo!\n"),
  });
  await expect(page.getByText("Legenda adicionada.")).toBeVisible();
  await chooseType(page, "Paradoxo");
  await chooseAreas(page, "Tempo");
  await page.getByRole("button", { name: "Publicar", exact: true }).click();
  await expect(page.getByRole("heading", { level: 1, name: title })).toBeVisible();

  const visitor = await browser.newPage();
  await visitor.goto(page.url());
  await expect(visitor.locator("video")).toHaveCount(0);
  await visitor.getByRole("button", { name: /^Assistir ao vídeo/ }).click();
  const player = visitor.locator("video");
  await expect(player).toHaveAttribute("src", /\/api\/videos\/.+\/stream$/);
  expect(await player.evaluate((element: HTMLVideoElement) => element.muted)).toBe(true);
  await expect(player.locator("track[kind=captions]")).toHaveAttribute("srclang", "pt-BR");
  const response = await visitor.request.get((await player.getAttribute("src"))!, { headers: { Range: "bytes=0-99" } });
  expect(response.status()).toBe(206);
  await visitor.close();
});
