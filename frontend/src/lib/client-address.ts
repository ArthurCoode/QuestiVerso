const ADDRESS = /^[0-9A-Fa-f:.]{2,45}$/;

export function clientAddress(headers: Headers): string | null {
  const candidates = [headers.get("x-real-ip"), headers.get("x-forwarded-for")?.split(",")[0]];
  for (const candidate of candidates) {
    const address = candidate?.trim();
    if (address && ADDRESS.test(address)) {
      return address;
    }
  }
  return null;
}
