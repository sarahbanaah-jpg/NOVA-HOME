import { createClient } from "npm:@supabase/supabase-js@2";

const cors = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
  "Content-Type": "application/json",
};
const reply = (body: unknown, status = 200) =>
  new Response(JSON.stringify(body), { status, headers: cors });
const clean = (value: unknown, max: number, fallback = "") =>
  String(value ?? fallback).replace(/[\u0000-\u001f\u007f]/g, "").trim().slice(0, max);

async function sha256(value: string): Promise<string> {
  const bytes = new Uint8Array(await crypto.subtle.digest("SHA-256", new TextEncoder().encode(value)));
  return Array.from(bytes, b => b.toString(16).padStart(2, "0")).join("");
}
function safeEqual(a: string, b: string): boolean {
  if (a.length !== b.length) return false;
  let diff = 0;
  for (let i = 0; i < a.length; i++) diff |= a.charCodeAt(i) ^ b.charCodeAt(i);
  return diff === 0;
}
function newSessionToken(): string {
  const bytes = crypto.getRandomValues(new Uint8Array(32));
  return Array.from(bytes, b => b.toString(16).padStart(2, "0")).join("");
}

Deno.serve(async (req: Request) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: cors });
  if (req.method !== "POST") return reply({ error: "POST required" }, 405);

  try {
    const suppliedKey = req.headers.get("apikey") ?? "";
    const acceptedKeys = [Deno.env.get("SUPABASE_ANON_KEY") ?? "", "sb_publishable_54Sme7i-L4s-m6wVwa0XCA_Se_XeUoI"];
    try {
      const configured = JSON.parse(Deno.env.get("SUPABASE_PUBLISHABLE_KEYS") ?? "{}");
      acceptedKeys.push(...Object.values(configured).filter((v): v is string => typeof v === "string"));
    } catch (_) { /* Legacy anon key remains supported. */ }
    if (!suppliedKey || !acceptedKeys.includes(suppliedKey)) return reply({ error: "Invalid application key." }, 401);

    const url = Deno.env.get("SUPABASE_URL");
    const serviceKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
    if (!url || !serviceKey) return reply({ error: "Community service is not configured." }, 503);
    const body = await req.json();
    const action = clean(body.action, 24);
    const admin = createClient(url, serviceKey, { auth: { persistSession: false, autoRefreshToken: false } });

    const ip = clean(req.headers.get("cf-connecting-ip") ?? req.headers.get("x-forwarded-for")?.split(",")[0] ?? "unknown", 80);
    const ipHash = await sha256("grimy-device-owner-login:" + ip);

    async function passwordAuthorized(): Promise<"ok" | "invalid" | "locked"> {
      const { data: locked, error: guardError } = await admin.rpc("grimy_device_owner_login_guard", {
        p_ip_hash: ipHash, p_success: false,
      });
      if (guardError) throw guardError;
      if (locked === true) return "locked";

      const password = clean(body.owner_password, 256);
      const { data: credential, error } = await admin.from("grimy_device_owner_credentials")
        .select("password_hash").eq("id", 1).maybeSingle();
      if (error) throw error;
      if (!credential?.password_hash || !password) return "invalid";
      const candidate = await sha256(password);
      if (!safeEqual(candidate, String(credential.password_hash))) return "invalid";

      const { error: resetError } = await admin.rpc("grimy_device_owner_login_guard", {
        p_ip_hash: ipHash, p_success: true,
      });
      if (resetError) throw resetError;
      return "ok";
    }

    async function sessionAuthorized(): Promise<boolean> {
      const token = clean(body.owner_session, 128);
      if (!/^[0-9a-f]{64}$/i.test(token)) return false;
      const tokenHash = await sha256(token);
      const { data, error } = await admin.from("grimy_device_owner_sessions")
        .select("token_hash").eq("token_hash", tokenHash)
        .gt("expires_at", new Date().toISOString()).maybeSingle();
      if (error) throw error;
      return Boolean(data);
    }

    if (action === "register") {
      const installationId = clean(body.installation_id, 36).toLowerCase();
      if (!/^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/.test(installationId))
        return reply({ error: "Invalid installation identifier." }, 400);
      const manufacturer = clean(body.manufacturer, 60, "Unknown");
      const model = clean(body.model, 80, "Android device");
      const androidVersion = clean(body.android_version, 30, "Unknown");
      const sdkInt = Number(body.sdk_int);
      const appVersion = clean(body.app_version, 20, "Unknown");
      const appVersionCode = Number(body.app_version_code);
      const primaryAbi = clean(body.primary_abi, 60, "Unknown");
      if (!Number.isInteger(sdkInt) || sdkInt < 1 || sdkInt > 100 ||
          !Number.isInteger(appVersionCode) || appVersionCode < 1 || appVersionCode > 2147483647)
        return reply({ error: "Invalid device version information." }, 400);
      const { error } = await admin.from("device_directory").upsert({
        installation_id: installationId, user_id: null, manufacturer, model,
        android_version: androidVersion, sdk_int: sdkInt,
        app_version: appVersion, app_version_code: appVersionCode,
        primary_abi: primaryAbi, last_seen: new Date().toISOString(),
      }, { onConflict: "installation_id" });
      if (error) throw error;
      return reply({ ok: true, registered: true });
    }

    if (action === "admin_login") {
      const auth = await passwordAuthorized();
      if (auth === "locked") return reply({ error: "Too many attempts. Try again in 15 minutes." }, 429);
      if (auth !== "ok") return reply({ error: "Owner password is incorrect." }, 401);
      const token = newSessionToken();
      const expiresAt = new Date(Date.now() + 12 * 60 * 60 * 1000).toISOString();
      const { error } = await admin.from("grimy_device_owner_sessions").insert({
        token_hash: await sha256(token), expires_at: expiresAt,
      });
      if (error) throw error;
      return reply({ ok: true, owner_session: token, expires_at: expiresAt });
    }

    if (action === "admin_list" || action === "admin_delete") {
      let authorized = await sessionAuthorized();
      if (!authorized && body.owner_password) {
        const auth = await passwordAuthorized();
        if (auth === "locked") return reply({ error: "Too many attempts. Try again in 15 minutes." }, 429);
        authorized = auth === "ok";
      }
      if (!authorized) return reply({ error: "Owner authentication required. Enter the owner password again." }, 401);

      const requesterFingerprint = await sha256("grimy-admin-audit:" + ip);
      if (action === "admin_list") {
        const { data, error, count } = await admin.from("device_directory")
          .select("installation_id,manufacturer,model,android_version,sdk_int,app_version,app_version_code,primary_abi,last_seen", { count: "exact" })
          .order("last_seen", { ascending: false }).limit(500);
        if (error) throw error;
        const cutoff = new Date(Date.now() - 90 * 24 * 60 * 60 * 1000).toISOString();
        const { count: activeCount, error: activeError } = await admin.from("device_directory")
          .select("installation_id", { count: "exact", head: true }).gte("last_seen", cutoff);
        if (activeError) throw activeError;
        const modelKeys = new Set((data ?? []).map((d: any) => clean(d.manufacturer, 60) + "|" + clean(d.model, 80)));
        await admin.from("grimy_device_admin_audit").insert({ action: "list", requester_fingerprint: requesterFingerprint });
        return reply({ ok: true, total_devices: count ?? 0, active_90_days: activeCount ?? 0,
          model_count: modelKeys.size, devices: data ?? [], limit: 500 });
      }

      const installationId = clean(body.installation_id, 36).toLowerCase();
      if (!/^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/.test(installationId))
        return reply({ error: "Invalid installation identifier." }, 400);
      const { data, error } = await admin.from("device_directory").delete()
        .eq("installation_id", installationId).select("installation_id");
      if (error) throw error;
      if (!data || data.length === 0) return reply({ error: "That device record no longer exists." }, 404);
      await admin.from("grimy_device_admin_audit").insert({
        action: "delete", installation_id: installationId, requester_fingerprint: requesterFingerprint,
      });
      return reply({ ok: true, removed: true });
    }

    if (action === "list") {
      const { data, error } = await admin.rpc("grimy_device_community_stats");
      if (error) throw error;
      const devices = (data ?? []).map((row: any) => ({
        manufacturer: clean(row.manufacturer, 60, "Unknown"),
        model: clean(row.model, 80, "Android device"),
        device_count: Number(row.device_count) || 0, platform: "Android",
      }));
      return reply({ ok: true, active_window_days: 90,
        total_devices: devices.reduce((sum: number, row: any) => sum + row.device_count, 0),
        device_models: devices,
        privacy: "Only aggregate device-model counts are public. No account names, emails, IMEI, serial numbers, or installation identifiers are returned.",
      });
    }

    if (action === "unregister") return reply({ error: "This action requires an authenticated account." }, 401);
    return reply({ error: "Unsupported action." }, 400);
  } catch (error) {
    console.error("grimy-device-community error", error);
    return reply({ error: error instanceof Error ? error.message : "Unexpected server error." }, 500);
  }
});