const PREFIX = "questiverso:";

function clear(storage: Storage) {
  const keys = Array.from({ length: storage.length }, (_, index) => storage.key(index)).filter((key): key is string => key?.startsWith(PREFIX) ?? false);
  keys.forEach((key) => storage.removeItem(key));
}

export function forgetLocalData(): void {
  try {
    clear(window.localStorage);
    clear(window.sessionStorage);
  } catch {
    return;
  }
}
