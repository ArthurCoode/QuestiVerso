export type ShareResult = "shared" | "copied" | "cancelled" | "failed";

export async function shareLink(title: string, path: string): Promise<ShareResult> {
  const url = new URL(path, window.location.origin).toString();
  if (typeof navigator.share === "function" && navigator.maxTouchPoints > 0) {
    try {
      await navigator.share({ title, url });
      return "shared";
    } catch (error) {
      if (error instanceof DOMException && error.name === "AbortError") {
        return "cancelled";
      }
    }
  }
  try {
    await navigator.clipboard.writeText(url);
    return "copied";
  } catch {
    return "failed";
  }
}
