import "jsr:@supabase/functions-js/edge-runtime.d.ts";

const cors = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
};
function b64url(input: Uint8Array | string): string {
  const bytes = typeof input === "string" ? new TextEncoder().encode(input) : input;
  let binary = "";
  for (const byte of bytes) binary += String.fromCharCode(byte);
  return btoa(binary).replaceAll("+", "-").replaceAll("/", "_").replaceAll("=", "");
}
function pemBytes(pem: string): Uint8Array {
  const clean = pem.replace(/-----BEGIN PRIVATE KEY-----|-----END PRIVATE KEY-----|\s/g, "");
  const raw = atob(clean);
  return Uint8Array.from(raw, (c) => c.charCodeAt(0));
}
async function fcmAccessToken(account: Record<string, string>): Promise<string> {
  const now = Math.floor(Date.now() / 1000);
  const header = b64url(JSON.stringify({ alg: "RS256", typ: "JWT" }));
  const claims = b64url(JSON.stringify({ iss: account.client_email, scope: "https://www.googleapis.com/auth/firebase.messaging", aud: "https://oauth2.googleapis.com/token", iat: now, exp: now + 3600 }));
  const unsigned = header + "." + claims;
  const key = await crypto.subtle.importKey("pkcs8", pemBytes(account.private_key), { name: "RSASSA-PKCS1-v1_5", hash: "SHA-256" }, false, ["sign"]);
  const signature = new Uint8Array(await crypto.subtle.sign("RSASSA-PKCS1-v1_5", key, new TextEncoder().encode(unsigned)));
  const response = await fetch("https://oauth2.googleapis.com/token", { method: "POST", headers: { "Content-Type": "application/x-www-form-urlencoded" }, body: new URLSearchParams({ grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer", assertion: unsigned + "." + b64url(signature) }) });
  const data = await response.json();
  if (!response.ok || !data.access_token) throw new Error("FCM OAuth token request failed");
  return data.access_token as string;
}
Deno.serve(async (req: Request) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: cors });
  if (req.method !== "POST") return new Response("Method not allowed", { status: 405, headers: cors });
  const url = Deno.env.get("SUPABASE_URL")!;
  const anon = Deno.env.get("SUPABASE_ANON_KEY")!;
  const service = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!;
  const auth = req.headers.get("Authorization") ?? "";
  if (!auth.startsWith("Bearer ")) return Response.json({ error: "Authentication required" }, { status: 401, headers: cors });
  const userResponse = await fetch(url + "/auth/v1/user", { headers: { apikey: anon, Authorization: auth } });
  if (!userResponse.ok) return Response.json({ error: "Invalid session" }, { status: 401, headers: cors });
  const user = await userResponse.json();
  let input: { message_id?: string };
  try { input = await req.json(); } catch { return Response.json({ error: "Invalid JSON" }, { status: 400, headers: cors }); }
  if (!input.message_id || !/^[0-9a-f-]{36}$/i.test(input.message_id)) return Response.json({ error: "A valid message_id is required" }, { status: 400, headers: cors });
  const accountRaw = Deno.env.get("FCM_SERVICE_ACCOUNT_JSON");
  if (!accountRaw) return Response.json({ error: "Push delivery is not configured yet" }, { status: 503, headers: cors });
  let account: Record<string, string>;
  try { account = JSON.parse(accountRaw); } catch { return Response.json({ error: "FCM service account secret is invalid" }, { status: 503, headers: cors }); }
  if (!account.project_id || !account.client_email || !account.private_key) return Response.json({ error: "FCM service account secret is incomplete" }, { status: 503, headers: cors });
  const headers = { apikey: service, Authorization: "Bearer " + service };
  const messageResponse = await fetch(url + "/rest/v1/grimy_messages?id=eq." + encodeURIComponent(input.message_id) + "&select=id,sender_id,recipient_id&limit=1", { headers });
  if (!messageResponse.ok) return Response.json({ error: "Could not verify message" }, { status: 502, headers: cors });
  const messages = await messageResponse.json();
  const message = messages[0];
  if (!message || message.sender_id !== user.id) return Response.json({ error: "Message not owned by caller" }, { status: 403, headers: cors });
  const tokenResponse = await fetch(url + "/rest/v1/nexora_push_tokens?user_id=eq." + encodeURIComponent(message.recipient_id) + "&select=fcm_token", { headers });
  if (!tokenResponse.ok) return Response.json({ error: "Could not load recipient devices" }, { status: 502, headers: cors });
  const devices = await tokenResponse.json();
  if (!devices.length) return Response.json({ sent: 0, reason: "Recipient has no registered devices" }, { headers: cors });
  const accessToken = await fcmAccessToken(account);
  let sent = 0;
  let failed = 0;
  for (const device of devices) {
    const response = await fetch("https://fcm.googleapis.com/v1/projects/" + encodeURIComponent(account.project_id) + "/messages:send", {
      method: "POST", headers: { Authorization: "Bearer " + accessToken, "Content-Type": "application/json" },
      body: JSON.stringify({ message: { token: device.fcm_token, notification: { title: "NEXORA", body: "You received a new message." }, data: { type: "direct_message", message_id: message.id }, android: { priority: "HIGH", notification: { channel_id: "nexora_messages", sound: "default" } } } }),
    });
    if (response.ok) sent++; else failed++;
  }
  return Response.json({ sent, failed }, { headers: cors });
});
