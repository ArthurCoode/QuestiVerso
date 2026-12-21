import http from "k6/http";
import { check, group, sleep } from "k6";

const BASE_URL = (__ENV.BASE_URL || "http://localhost:8080").replace(/\/$/, "");
const EMAIL = __ENV.LOADTEST_EMAIL || "";
const PASSWORD = __ENV.LOADTEST_PASSWORD || "";
const PEAK = Number(__ENV.PEAK || 30);
const RAMP = __ENV.RAMP || "1m";
const HOLD = __ENV.HOLD || "3m";

export const options = {
  scenarios: {
    visitantes: {
      executor: "ramping-vus",
      exec: "visitor",
      stages: [
        { duration: RAMP, target: PEAK },
        { duration: HOLD, target: PEAK },
        { duration: "10s", target: 0 },
      ],
    },
    ...(EMAIL
      ? {
          pessoas_logadas: {
            executor: "ramping-vus",
            exec: "member",
            stages: [
              { duration: RAMP, target: Math.ceil(PEAK / 3) },
              { duration: HOLD, target: Math.ceil(PEAK / 3) },
              { duration: "10s", target: 0 },
            ],
          },
        }
      : {}),
  },
  thresholds: {
    http_req_failed: ["rate<0.01"],
    "http_req_duration{kind:feed}": ["p(95)<800"],
    "http_req_duration{kind:quest}": ["p(95)<500"],
    "http_req_duration{kind:answers}": ["p(95)<500"],
    "http_req_duration{kind:other}": ["p(95)<800"],
  },
};

function get(path, kind) {
  const response = http.get(`${BASE_URL}${path}`, { tags: { kind } });
  check(response, { [`${kind} 200`]: (r) => r.status === 200 });
  return response;
}

function readQuest(feed) {
  const items = feed.status === 200 ? feed.json("items") || [] : [];
  if (items.length === 0) {
    return;
  }
  const quest = items[Math.floor(Math.random() * items.length)].quest;
  get(`/api/quests/${quest.id}`, "quest");
  get(`/api/quests/${quest.id}/contributions?level=surface`, "answers");
  sleep(1 + Math.random() * 2);
  get(`/api/quests/${quest.id}/contributions?level=orbit`, "answers");
}

export function visitor() {
  group("visitante", () => {
    const feed = get("/api/feed?tab=for_you", "feed");
    sleep(1 + Math.random() * 2);
    readQuest(feed);
    get("/api/rituals/today", "other");
    get("/api/labs", "other");
    get("/api/quests?area=tempo", "other");
  });
  sleep(2 + Math.random() * 3);
}

export function member() {
  const jar = http.cookieJar();
  if (!jar.cookiesForURL(BASE_URL).SESSION) {
    const csrf = http.get(`${BASE_URL}/api/auth/csrf`).json();
    const login = http.post(`${BASE_URL}/api/auth/login`, JSON.stringify({ email: EMAIL, password: PASSWORD }), {
      headers: { "Content-Type": "application/json", [csrf.headerName]: csrf.token },
      tags: { kind: "other" },
    });
    check(login, { "login 200": (r) => r.status === 200 });
  }
  group("pessoa logada", () => {
    const feed = get("/api/feed?tab=for_you", "feed");
    get("/api/me/notifications/unread", "other");
    sleep(1 + Math.random() * 2);
    readQuest(feed);
    get("/api/feed?tab=following", "feed");
  });
  sleep(2 + Math.random() * 3);
}
