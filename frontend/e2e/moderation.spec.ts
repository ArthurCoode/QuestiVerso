import { expect, test, type Page } from "@playwright/test";
import { createQuest, logIn, newAccount, register } from "./helpers";

async function becomeModerator(page: Page) {
  await page.evaluate(async () => {
    const { headerName, token } = await (await fetch("/api/auth/csrf")).json();
    const response = await fetch("/api/e2e/me/moderator", { method: "PUT", headers: { [headerName]: token } });
    if (!response.ok) {
      throw new Error(`promotion failed: ${response.status}`);
    }
  });
}

function chat(page: Page) {
  return page.getByRole("region", { name: "Conversa do laboratório" });
}

test("people report a quest and the moderation takes it down", async ({ page, browser }) => {
  const ana = newAccount("Ana");
  const anaPage = await browser.newPage();
  await register(anaPage, ana);
  const title = `Por que o mar é salgado ${ana.username}?`;
  const path = await createQuest(anaPage, title);

  await register(page, newAccount("Bia"), path);
  await page.goto(path);
  await page.getByRole("button", { name: "Opções da quest" }).click();
  await page.getByRole("button", { name: "Denunciar" }).click();
  const report = page.getByRole("dialog", { name: "Denunciar" });
  await expect(report.getByText(title)).toBeVisible();
  await expect(report.getByRole("button", { name: "Enviar denúncia" })).toBeDisabled();
  await report.getByRole("radio", { name: /Spam ou propaganda/ }).check();
  await report.getByLabel("Detalhes (opcional)").fill("Só link de loja.");
  await report.getByRole("button", { name: "Enviar denúncia" }).click();
  await expect(report.getByText("Obrigado por avisar")).toBeVisible();
  await report.getByRole("button", { name: "Fechar" }).click();

  const carla = await browser.newPage();
  await register(carla, newAccount("Carla"));
  await carla.goto("/configuracoes");
  await expect(carla.getByRole("link", { name: "Painel de moderação" })).toHaveCount(0);
  await becomeModerator(carla);
  await carla.reload();
  await carla.getByRole("link", { name: "Painel de moderação" }).click();
  await expect(carla).toHaveURL("/moderacao");
  const card = carla.getByRole("article", { name: `Quest: ${title}` });
  await expect(card.getByRole("list", { name: "Motivos" })).toContainText("Spam ou propaganda");
  await expect(card).toContainText("Só link de loja.");
  await card.getByRole("button", { name: "Esconder" }).click();
  const confirm = carla.getByRole("dialog", { name: "Confirmar ação" });
  await confirm.getByLabel("Nota para o histórico (opcional)").fill("Propaganda");
  await confirm.getByRole("button", { name: "Confirmar" }).click();
  await expect(carla.getByText(`Escondeu: ${title}`)).toBeVisible();
  await expect(card).toHaveCount(0);
  await carla.getByRole("button", { name: "Histórico" }).click();
  await expect(carla.getByRole("list", { name: "Histórico de moderação" })).toContainText("Escondeu quest · Propaganda");

  await anaPage.goto(path);
  await expect(anaPage.getByRole("heading", { level: 1, name: "Quest removida" })).toBeVisible();
  await page.goto(path);
  await expect(page.getByRole("heading", { level: 1, name: "Não encontramos esta página" })).toBeVisible();

  const visitor = await browser.newPage();
  await visitor.goto("/moderacao");
  await expect(visitor).toHaveURL(/\/entrar\?voltar=/);
  await anaPage.goto("/moderacao");
  await expect(anaPage.getByRole("heading", { level: 1, name: "Não encontramos esta página" })).toBeVisible();
  await Promise.all([anaPage.close(), carla.close(), visitor.close()]);
});

test("people block someone and stop seeing each other", async ({ page, browser }) => {
  const bia = newAccount("Bia");
  const biaPage = await browser.newPage();
  await register(biaPage, bia);
  const path = await createQuest(biaPage, `O que é o tempo ${bia.username}?`);
  await biaPage.close();

  await register(page, newAccount("Ana"));
  await page.goto(`/u/${bia.username}`);
  await page.getByRole("button", { name: "Opções do perfil de Bia" }).click();
  await page.getByRole("button", { name: "Bloquear" }).click();
  await page.getByRole("alertdialog").getByRole("button", { name: "Bloquear" }).click();
  await expect(page.getByText("Você bloqueou esta pessoa.")).toBeVisible();
  await expect(page.getByRole("button", { name: /Seguir/ })).toHaveCount(0);

  await page.goto(path);
  await expect(page.getByRole("heading", { level: 1, name: "Não encontramos esta página" })).toBeVisible();

  await page.goto("/configuracoes");
  const blocked = page.getByRole("list", { name: "Pessoas bloqueadas" });
  await expect(blocked).toContainText(`@${bia.username}`);
  await page.getByRole("button", { name: "Desbloquear Bia" }).click();
  await expect(page.getByText("Você não bloqueou ninguém.")).toBeVisible();
  await page.goto(path);
  await expect(page.getByRole("heading", { level: 1, name: `O que é o tempo ${bia.username}?` })).toBeVisible();
});

test("people change their password and use the new one", async ({ page }) => {
  const account = newAccount("Ana");
  await register(page, account);
  await page.goto("/configuracoes");

  await page.getByLabel("Senha atual").fill("senha errada demais");
  await page.getByLabel("Nova senha").fill("outra senha bem longa");
  await page.getByRole("button", { name: "Trocar senha" }).click();
  await expect(page.getByText("A senha atual não confere")).toBeVisible();

  await page.getByLabel("Senha atual").fill("uma senha bem longa");
  await page.getByLabel("Nova senha").fill("outra senha bem longa");
  await page.getByRole("button", { name: "Trocar senha" }).click();
  await expect(page.getByText("Senha trocada.", { exact: false })).toBeVisible();
  await expect(page.getByLabel("Senha atual")).toHaveValue("");

  await page.getByRole("button", { name: "Sair dos outros aparelhos" }).click();
  await expect(page.getByText("Só este aparelho continua na sua conta.", { exact: false })).toBeVisible();

  await page.getByRole("button", { name: "Sair", exact: true }).click();
  await expect(page.getByRole("link", { name: "Entrar", exact: true })).toBeVisible();
  await page.goto("/entrar");
  await logIn(page, account, "outra senha bem longa");
  await expect(page.getByRole("link", { name: "Perfil" })).toBeVisible();
});

test("the host removes someone and takes the board back", async ({ page, browser }) => {
  const ana = newAccount("Ana");
  await register(page, ana);
  await createQuest(page, `Por que o gelo boia ${ana.username}?`);
  await page.getByRole("button", { name: "Laboratórios" }).click();
  const sheet = page.getByRole("dialog", { name: "Laboratórios" });
  await sheet.getByText("Explorar", { exact: true }).click();
  await sheet.getByRole("button", { name: "Abrir laboratório" }).click();
  await expect(page).toHaveURL(/\/lab\/[0-9a-f-]+$/);
  const path = new URL(page.url()).pathname;

  const biaPage = await browser.newPage();
  await register(biaPage, newAccount("Bia"));
  await biaPage.goto(path);
  await biaPage.getByRole("textbox", { name: "Mensagem" }).fill("spam spam spam");
  await biaPage.keyboard.press("Enter");
  await expect(chat(page).getByRole("article", { name: "Mensagem de Bia" })).toContainText("spam spam spam");

  await page.getByRole("button", { name: "Opções do laboratório" }).click();
  await page.getByRole("button", { name: "Remover pessoas" }).click();
  await page.getByRole("dialog", { name: "Pessoas na conversa" }).getByRole("button", { name: "Remover Bia" }).click();
  await page.getByRole("alertdialog").getByRole("button", { name: "Remover" }).click();
  await expect(biaPage.getByText("Você foi removido deste laboratório.")).toBeVisible();
  await expect(biaPage.getByRole("textbox", { name: "Mensagem" })).toHaveCount(0);
  await expect(page.getByText("Bia foi removido do laboratório.")).toBeVisible();

  await page.getByRole("button", { name: "Opções do laboratório" }).click();
  await page.getByRole("button", { name: "Voltar a conversa" }).click();
  const revert = page.getByRole("dialog", { name: "Voltar a conversa" });
  await revert.getByRole("slider", { name: "Ponto da conversa" }).fill("0");
  await expect(revert.getByText("Conversa vazia", { exact: true })).toBeVisible();
  await revert.getByRole("button", { name: "Voltar a conversa para cá" }).click();
  await expect(page.getByText("A conversa voltou ao ponto escolhido.")).toBeVisible();
  await expect(chat(page).getByRole("article")).toHaveCount(0);

  await biaPage.reload();
  await expect(biaPage.getByText("Você foi removido deste laboratório.")).toBeVisible();
  await biaPage.close();
});
