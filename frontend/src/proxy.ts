import { NextResponse, type NextRequest } from "next/server";
import { clientAddress } from "./lib/client-address";

export function proxy(request: NextRequest) {
  const headers = new Headers(request.headers);
  headers.delete("x-qv-client-ip");
  headers.delete("x-qv-proxy-secret");
  const secret = process.env.PROXY_SECRET;
  const address = clientAddress(request.headers);
  if (secret && address) {
    headers.set("x-qv-client-ip", address);
    headers.set("x-qv-proxy-secret", secret);
  }
  return NextResponse.next({ request: { headers } });
}

export const config = {
  matcher: "/api/:path*",
};
