import { defineConfig, devices } from "@playwright/test";

const FRONTEND_PORT = 3100;
const BACKEND_PORT = 18080;
const PROXY_SECRET = "segredo-do-proxy-nos-testes";
const maven = process.platform === "win32" ? ".\\mvnw.cmd" : "./mvnw";

export default defineConfig({
  testDir: "./e2e",
  timeout: 45_000,
  expect: { timeout: 10_000 },
  workers: 2,
  reporter: "list",
  use: {
    baseURL: `http://localhost:${FRONTEND_PORT}`,
    locale: "pt-BR",
    trace: "retain-on-failure",
    storageState: {
      cookies: [{ name: "qv_abertura", value: "1", domain: "localhost", path: "/", expires: -1, httpOnly: false, secure: false, sameSite: "Lax" }],
      origins: [],
    },
  },
  projects: [
    { name: "desktop", use: { ...devices["Desktop Chrome"], channel: "chrome" } },
    { name: "mobile", use: { ...devices["Pixel 7"], channel: "chrome" } },
  ],
  webServer: [
    {
      command: `${maven} -B -q spring-boot:test-run`,
      cwd: "../backend",
      env: { SERVER_PORT: String(BACKEND_PORT), PROXY_SECRET },
      url: `http://localhost:${BACKEND_PORT}/api/areas`,
      timeout: 240_000,
    },
    {
      command: `npm run build && npm run start -- -p ${FRONTEND_PORT}`,
      env: {
        BACKEND_URL: `http://localhost:${BACKEND_PORT}`,
        LAB_SOCKET_URL: `ws://localhost:${BACKEND_PORT}`,
        NEXT_DIST_DIR: ".next-e2e",
        NEXT_TELEMETRY_DISABLED: "1",
        SITE_URL: "https://questi-verso.vercel.app",
        GOOGLE_SITE_VERIFICATION: "",
        BING_SITE_VERIFICATION: "",
        PROXY_SECRET,
        LEGAL_CONTROLLER: "Equipe QuestiVerso de teste",
        PRIVACY_CONTACT_EMAIL: "privacidade@example.com",
      },
      url: `http://localhost:${FRONTEND_PORT}/entrar`,
      timeout: 240_000,
    },
  ],
});
