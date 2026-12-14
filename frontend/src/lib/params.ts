export function oneOf<T extends string>(options: readonly T[], value: string | string[] | undefined): T | undefined {
  return options.find((option) => option === value);
}

export function safeReturnPath(value: string | string[] | null | undefined): string {
  if (typeof value !== "string" || !value.startsWith("/")) {
    return "/";
  }
  const base = "http://internal.invalid";
  try {
    const url = new URL(value, base);
    return url.origin === base ? url.pathname + url.search + url.hash : "/";
  } catch {
    return "/";
  }
}

export function loginPath(returnTo: string): string {
  return `/entrar?voltar=${encodeURIComponent(returnTo)}`;
}
