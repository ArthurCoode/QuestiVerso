import zlib from "node:zlib";
import { expect, test, type Page } from "@playwright/test";

const PASSWORD = "uma senha bem longa";

export type Account = { username: string; name: string; email: string };

let counter = 0;

export function newAccount(name: string): Account {
  const username = `t${Date.now().toString(36)}_${process.pid.toString(36)}_${counter++}`;
  return { username, name, email: `${username}@example.com` };
}

export async function skipOpening(page: Page) {
  await page.context().addCookies([{ name: "qv_abertura", value: "1", url: test.info().project.use.baseURL! }]);
}

export async function register(page: Page, account: Account, returnTo = "/") {
  await skipOpening(page);
  await page.goto(`/cadastro?voltar=${encodeURIComponent(returnTo)}`);
  await page.getByLabel("Nome de exibição").fill(account.name);
  await page.getByLabel("Nome de usuário").fill(account.username);
  await page.getByLabel("Data de nascimento").fill("1990-05-20");
  await page.getByLabel("E-mail").fill(account.email);
  await page.getByLabel("Senha").fill(PASSWORD);
  await page.getByRole("checkbox", { name: /aceito os Termos de Uso/ }).check();
  await page.getByRole("button", { name: "Criar conta" }).click();
  await expect(page.getByRole("link", { name: "Perfil" })).toBeVisible();
}

export async function logIn(page: Page, account: Account, password = PASSWORD) {
  await page.getByLabel("E-mail").fill(account.email);
  await page.getByLabel("Senha").fill(password);
  await page.getByRole("button", { name: "Entrar" }).click();
}

export async function chooseType(page: Page, name: string) {
  await page.getByRole("button", { name: "Escolher tipo" }).click();
  const sheet = page.getByRole("dialog", { name: "Que tipo de pergunta?" });
  await sheet.getByRole("radio", { name }).check();
  await expect(sheet).toBeHidden();
}

export async function chooseAreas(page: Page, ...names: string[]) {
  await page.getByRole("button", { name: "Escolher áreas" }).click();
  const sheet = page.getByRole("dialog", { name: /^Áreas/ });
  for (const name of names) {
    await sheet.getByRole("checkbox", { name }).check();
  }
  await sheet.getByRole("button", { name: "Pronto" }).click();
  await expect(sheet).toBeHidden();
}

export async function createQuest(page: Page, title: string, context = ""): Promise<string> {
  await page.goto("/nova");
  await page.getByLabel("Pergunta", { exact: true }).fill(title);
  if (context) {
    await page.getByRole("button", { name: "Adicionar contexto" }).click();
    await page.getByLabel("Contexto (opcional)").fill(context);
  }
  await chooseType(page, "Paradoxo");
  await chooseAreas(page, "Tempo");
  await page.getByRole("button", { name: "Publicar", exact: true }).click();
  await expect(page.getByRole("heading", { level: 1, name: title })).toBeVisible();
  return new URL(page.url()).pathname;
}

export function answersSheet(page: Page) {
  return page.getByRole("dialog", { name: "Respostas" });
}

export function levelTabs(page: Page) {
  return page.getByRole("navigation", { name: "Níveis de profundidade" });
}

export async function answer(page: Page, body: string) {
  await page.getByRole("button", { name: /^Responder (na|no) / }).click();
  await page.getByLabel("Sua resposta").fill(body);
  await page.getByRole("button", { name: "Publicar resposta" }).click();
  await expect(page.getByRole("status").filter({ hasText: "Resposta publicada." })).toBeVisible();
}

export function pngOf(width: number, height: number): Buffer {
  const crcTable = Array.from({ length: 256 }, (_, n) => {
    let c = n;
    for (let k = 0; k < 8; k++) {
      c = c & 1 ? 0xedb88320 ^ (c >>> 1) : c >>> 1;
    }
    return c >>> 0;
  });
  const crc = (bytes: Buffer) => {
    let c = 0xffffffff;
    for (const byte of bytes) {
      c = crcTable[(c ^ byte) & 0xff]! ^ (c >>> 8);
    }
    return (c ^ 0xffffffff) >>> 0;
  };
  const chunk = (type: string, data: Buffer) => {
    const length = Buffer.alloc(4);
    length.writeUInt32BE(data.length);
    const body = Buffer.concat([Buffer.from(type, "ascii"), data]);
    const sum = Buffer.alloc(4);
    sum.writeUInt32BE(crc(body));
    return Buffer.concat([length, body, sum]);
  };
  const header = Buffer.alloc(13);
  header.writeUInt32BE(width, 0);
  header.writeUInt32BE(height, 4);
  header.set([8, 2, 0, 0, 0], 8);
  const rows = Buffer.alloc((width * 3 + 1) * height);
  for (let y = 0; y < height; y++) {
    for (let x = 0; x < width; x++) {
      rows.set([(x * 255) / width, 90, (y * 255) / height], y * (width * 3 + 1) + 1 + x * 3);
    }
  }
  return Buffer.concat([
    Buffer.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a]),
    chunk("IHDR", header),
    chunk("IDAT", zlib.deflateSync(rows)),
    chunk("IEND", Buffer.alloc(0)),
  ]);
}

export async function seedQuests(page: Page, marker: string, count: number) {
  await page.evaluate(
    async ({ marker, count }) => {
      const { headerName, token } = await (await fetch("/api/auth/csrf")).json();
      for (let i = 0; i < count; i++) {
        await fetch("/api/quests", {
          method: "POST",
          headers: { "Content-Type": "application/json", [headerName]: token },
          body: JSON.stringify({ title: `Pergunta ${marker} ${i}`, type: "steelman", areas: ["historia-ciencia"] }),
        });
      }
    },
    { marker, count },
  );
}

export async function expectNoSidewaysScroll(page: Page) {
  const overflow = await page.evaluate(() => document.documentElement.scrollWidth - document.documentElement.clientWidth);
  expect(overflow).toBe(0);
}
