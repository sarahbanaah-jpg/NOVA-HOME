import "jsr:@supabase/functions-js/edge-runtime.d.ts";

const PROJECT_URL = Deno.env.get("SUPABASE_URL")!;
const SERVICE_KEY = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY")!;
const BUCKET = "grimy-share";
const MAX_BYTES = 50 * 1024 * 1024;
const cors = { "Access-Control-Allow-Origin": "*", "Access-Control-Allow-Headers": "authorization, apikey, content-type", "Access-Control-Allow-Methods": "POST, OPTIONS", "Content-Type": "application/json" };

function json(data: unknown, status = 200) { return new Response(JSON.stringify(data), { status, headers: cors }); }
function cleanName(value: string) { return value.replaceAll("/", "_").replaceAll("\\\\", "_").replace(/[\\x00-\\x1f]/g, "_").slice(0, 120) || "shared-file"; }
async function digest(value: string) {
  const bytes = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(value));
  return Array.from(new Uint8Array(bytes)).map(x => x.toString(16).padStart(2, "0")).join("");
}
function randomCode() {
  const alphabet = "23456789ABCDEFGHJKLMNPQRSTUVWXYZ";
  const bytes = crypto.getRandomValues(new Uint8Array(12));
  return Array.from(bytes, b => alphabet[b % alphabet.length]).join("");
}
async function storage(path: string, action: "upload" | "download", seconds = 600) {
  const encoded = path.split("/").map(encodeURIComponent).join("/");
  const endpoint = action === "upload"
    ? `${PROJECT_URL}/storage/v1/object/upload/sign/${BUCKET}/${encoded}`
    : `${PROJECT_URL}/storage/v1/object/sign/${BUCKET}/${encoded}`;
  const response = await fetch(endpoint, {
    method: "POST",
    headers: { "Authorization": `Bearer ${SERVICE_KEY}`, "apikey": SERVICE_KEY, "Content-Type": "application/json" },
    body: JSON.stringify(action === "upload" ? { upsert: false } : { expiresIn: seconds, download: true })
  });
  const body = await response.json().catch(() => ({}));
  if (!response.ok) throw new Error(body.message || body.error || "Storage signing failed");
  const signed = body.signedURL || body.signedUrl || body.url;
  if (!signed) throw new Error("Storage did not return a signed URL");
  if (signed.startsWith("http")) return signed;\n  if (signed.startsWith("/storage/v1/")) return PROJECT_URL + signed;\n  if (signed.startsWith("/object/")) return PROJECT_URL + "/storage/v1" + signed;\n  return PROJECT_URL + "/storage/v1/" + signed.replace(/^\\/+/, "");
}
async function rest(path: string, init: RequestInit = {}) {
  const response = await fetch(`${PROJECT_URL}/rest/v1/${path}`, {
    ...init,
    headers: { "Authorization": `Bearer ${SERVICE_KEY}`, "apikey": SERVICE_KEY, "Content-Type": "application/json", "Prefer": "return=representation", ...(init.headers || {}) }
  });
  const body = await response.text();
  if (!response.ok) throw new Error(body || "Database request failed");
  return body ? JSON.parse(body) : [];
}

Deno.serve(async (req: Request) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: cors });
  if (req.method !== "POST") return json({ error: "POST required" }, 405);
  try {
    const input = await req.json();
    const action = String(input.action || "");
    if (action === "create") {
      const fileName = cleanName(String(input.file_name || ""));
      const contentType = String(input.content_type || "application/octet-stream").slice(0, 120);
      const size = Number(input.size_bytes);
      if (!Number.isSafeInteger(size) || size <= 0 || size > MAX_BYTES) return json({ error: "File must be between 1 byte and 50 MB." }, 400);
      if (!(contentType.startsWith("image/") || contentType.startsWith("audio/") || contentType.startsWith("video/") || ["application/pdf", "text/plain", "application/octet-stream"].includes(contentType))) return json({ error: "This file type is not supported." }, 415);
      const code = randomCode();
      const id = crypto.randomUUID();
      const path = `${id}/${fileName}`;
      const expires = new Date(Date.now() + 48 * 60 * 60 * 1000).toISOString();
      await rest("grimy_share_items", { method: "POST", body: JSON.stringify({ id, code_hash: await digest(code), object_path: path, file_name: fileName, content_type: contentType, size_bytes: size, expires_at: expires }) });
      try {
        const uploadUrl = await storage(path, "upload");
        return json({ share_id: id, share_code: code, upload_url: uploadUrl, expires_at: expires });
      } catch (e) {
        await rest(`grimy_share_items?id=eq.${id}`, { method: "DELETE" }).catch(() => {});
        throw e;
      }
    }
    if (action === "complete") {
      const id = String(input.share_id || "");
      if (!/^[0-9a-f-]{36}$/i.test(id)) return json({ error: "Invalid share." }, 400);
      const rows = await rest(`grimy_share_items?id=eq.${encodeURIComponent(id)}&select=object_path,expires_at`);
      if (!rows.length || new Date(rows[0].expires_at).getTime() < Date.now()) return json({ error: "Share expired." }, 404);
      const objectPath = String(rows[0].object_path).split("/").map(encodeURIComponent).join("/");
      const head = await fetch(`${PROJECT_URL}/storage/v1/object/${BUCKET}/${objectPath}`, { method: "HEAD", headers: { "Authorization": `Bearer ${SERVICE_KEY}`, "apikey": SERVICE_KEY } });
      if (!head.ok) return json({ error: "Uploaded file was not found." }, 400);
      await rest(`grimy_share_items?id=eq.${encodeURIComponent(id)}`, { method: "PATCH", body: JSON.stringify({ uploaded_at: new Date().toISOString() }) });
      return json({ ok: true });
    }
    if (action === "resolve") {
      const code = String(input.share_code || "").replace(/[^23456789ABCDEFGHJKLMNPQRSTUVWXYZ]/gi, "").toUpperCase();
      if (code.length !== 12) return json({ error: "Invalid share code." }, 400);
      const hash = await digest(code);
      const rows = await rest(`grimy_share_items?code_hash=eq.${hash}&select=id,object_path,file_name,content_type,size_bytes,expires_at,uploaded_at,revoked_at,download_count`);
      if (!rows.length) return json({ error: "Share code not found." }, 404);
      const item = rows[0];
      if (item.revoked_at || !item.uploaded_at || new Date(item.expires_at).getTime() < Date.now()) return json({ error: "This share has expired, been revoked or is not ready." }, 410);
      if (Number(item.download_count) >= 20) return json({ error: "This share has reached its download limit." }, 429);
      const downloadUrl = await storage(item.object_path, "download", 600);
      await rest(`grimy_share_items?id=eq.${encodeURIComponent(item.id)}`, { method: "PATCH", body: JSON.stringify({ download_count: Number(item.download_count) + 1 }) });
      return json({ download_url: downloadUrl, file_name: item.file_name, content_type: item.content_type, size_bytes: item.size_bytes, expires_at: item.expires_at });
    }
    return json({ error: "Unknown action." }, 400);
  } catch (error) {
    console.error("grimy-share error", error);
    return json({ error: "Share service is temporarily unavailable." }, 500);
  }
});
