"use client";

import { useEffect, useRef, useState } from "react";
import { apiGet } from "./api-client";
import { ApiError } from "./api-error";
import type { Page } from "./types";

type State = { loading: boolean; error?: string };

function scrollerOf(element: HTMLElement): HTMLElement | null {
  for (let parent = element.parentElement; parent; parent = parent.parentElement) {
    if (["auto", "scroll"].includes(getComputedStyle(parent).overflowY)) {
      return parent;
    }
  }
  return null;
}

export function usePaged<T, R = T>(
  firstPage: Page<T>,
  pathFor: (cursor: string) => string,
  keyOf: (item: T) => string,
  adapt: (page: Page<R>) => Page<T> = (page) => page as unknown as Page<T>,
) {
  const sentinelRef = useRef<HTMLDivElement>(null);
  const [page, setPage] = useState(firstPage);
  const [state, setState] = useState<State>({ loading: false });
  const busy = useRef(false);

  async function loadMore() {
    if (!page.nextCursor || busy.current) {
      return;
    }
    busy.current = true;
    setState({ loading: true });
    try {
      const next = adapt(await apiGet<Page<R>>(pathFor(page.nextCursor)));
      setPage((current) => {
        const known = new Set(current.items.map(keyOf));
        return { items: [...current.items, ...next.items.filter((item) => !known.has(keyOf(item)))], nextCursor: next.nextCursor };
      });
      setState({ loading: false });
    } catch (error) {
      setState({ loading: false, error: error instanceof ApiError ? error.message : "Não foi possível carregar mais." });
    } finally {
      busy.current = false;
    }
  }

  const loadMoreRef = useRef(loadMore);
  useEffect(() => {
    loadMoreRef.current = loadMore;
  });

  useEffect(() => {
    const sentinel = sentinelRef.current;
    if (!sentinel || state.error || !page.nextCursor) {
      return;
    }
    const observer = new IntersectionObserver(([entry]) => entry?.isIntersecting && loadMoreRef.current(), {
      root: scrollerOf(sentinel),
      rootMargin: "600px",
    });
    observer.observe(sentinel);
    return () => observer.disconnect();
  }, [state.error, page.nextCursor]);

  return { page, setPage, loading: state.loading, error: state.error, loadMore: () => loadMoreRef.current(), sentinelRef };
}
