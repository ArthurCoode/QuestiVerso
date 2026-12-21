import AxeBuilder from "@axe-core/playwright";
import { expect, test, type Page } from "@playwright/test";
import { answer, createQuest, newAccount, pngOf, register } from "./helpers";

const WCAG = ["wcag2a", "wcag2aa", "wcag21a", "wcag21aa", "wcag22aa"];

async function expectAccessible(page: Page, path: string) {
  await page.goto(path);
  await page.locator("main").first().waitFor();
  await page.waitForTimeout(300);
  const result = await new AxeBuilder({ page }).withTags(WCAG).analyze();
  const problems = result.violations.map((violation) => `${path} ${violation.id}: ${violation.nodes.map((node) => `${node.target.join(" ")} ${node.failureSummary ?? ""}`).join(", ")}`);
  expect(problems).toEqual([]);
}

test("the pages a visitor sees meet WCAG AA", async ({ page, browser }, info) => {
  test.setTimeout(120_000);
  const account = newAccount("Acessivel");
  await register(page, account);
  const quest = await createQuest(page, "Por que sonhamos com coisas que nunca vimos?", "Uma pergunta para conferir a acessibilidade.");
  await answer(page, "Porque o cérebro recombina pedaços de memórias em cenas novas.");

  const visitor = await (await browser.newContext({ ...info.project.use, baseURL: info.project.use.baseURL, storageState: info.project.use.storageState })).newPage();
  for (const path of ["/", "/explorar", "/explorar?area=mente", quest, `${quest}?nivel=superficie`, `/u/${account.username}`, `/u/${account.username}?aba=respostas`, "/salas", "/entrar", "/cadastro", "/termos", "/privacidade", "/seguranca", "/rituais", "/rituais?aba=semana", "/esqueci-a-senha", "/nova-senha?codigo=x", "/confirmar-email?codigo=x", "/autorizar?codigo=x", "/pagina-que-nao-existe"]) {
    await expectAccessible(visitor, path);
  }
  await visitor.close();
});

test("the pages a signed-in person uses meet WCAG AA", async ({ page }) => {
  test.setTimeout(120_000);
  const account = newAccount("Logada");
  await register(page, account);
  const quest = await createQuest(page, "Como a luz sabe o caminho mais rápido?", "Outra pergunta para conferir.");
  for (const path of ["/", "/seguindo", "/nova", `${quest}/editar`, "/configuracoes", "/notificacoes", `/u/${account.username}`, `/u/${account.username}/seguidores`, "/pedidos", "/responsavel"]) {
    await expectAccessible(page, path);
  }
});

test("a quest image carries the description its author wrote", async ({ page }) => {
  await register(page, newAccount("Descreve"));
  await page.goto("/nova");
  await page.getByLabel("Pergunta", { exact: true }).fill("O que o céu de Marte mostra ao entardecer?");
  await page.locator('input[type=file][accept="image/*"]').setInputFiles({ name: "ceu.png", mimeType: "image/png", buffer: pngOf(600, 600) });
  const description = page.getByLabel(/Descreva a imagem/);
  await expect(description).toBeVisible();
  await description.fill("  Pôr do sol azulado visto do solo de Marte  ");
  await expect(page.locator("form img")).toHaveAttribute("alt", "  Pôr do sol azulado visto do solo de Marte  ");
});
