"use client";

import { usePathname } from "next/navigation";
import { useEffect, useState } from "react";
import { apiGet } from "./api-client";
import { NOTIFICATIONS_READ_EVENT } from "./notifications";

const EVERY = 60_000;
const AT_MOST_EVERY = 15_000;

let lastAsked = 0;

export function useUnread(enabled: boolean): number {
  const pathname = usePathname();
  const [count, setCount] = useState(0);

  useEffect(() => {
    if (!enabled) {
      return;
    }
    let alive = true;
    const refresh = () => {
      if (document.visibilityState !== "visible" || Date.now() - lastAsked < AT_MOST_EVERY) {
        return;
      }
      lastAsked = Date.now();
      apiGet<{ count: number }>("/api/me/notifications/unread")
        .then((result) => alive && setCount(result.count))
        .catch(() => undefined);
    };
    const cleared = () => setCount(0);
    refresh();
    const timer = window.setInterval(refresh, EVERY);
    document.addEventListener("visibilitychange", refresh);
    window.addEventListener(NOTIFICATIONS_READ_EVENT, cleared);
    return () => {
      alive = false;
      window.clearInterval(timer);
      document.removeEventListener("visibilitychange", refresh);
      window.removeEventListener(NOTIFICATIONS_READ_EVENT, cleared);
    };
  }, [enabled, pathname]);

  return enabled ? count : 0;
}
