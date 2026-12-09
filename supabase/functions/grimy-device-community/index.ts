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
    if (!suppliedKey || !acceptedKeys.includes(suppliedKey)) {
      return reply({ error: "Invalid application key." }, 401);
    }

    const url = Deno.env.get("SUPABASE_URL");
    const serviceKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
    if (!url || !serviceKey) return reply({ error: "Community service is not configured." }, 503);
    const body = await req.json();
    const action = clean(body.action, 20);
    const admin = createClient(url, serviceKey, {
      auth: { persistSession: false, autoRefreshToken: false },
    });

    if (action === "register") {
      const installationId = clean(body.installation_id, 36).toLowerCase();
      if (!/^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/.test(installationId)) {
        return reply({ error: "Invalid installation identifier." }, 400);
      }
      const manufacturer = clean(body.manufacturer, 60, "Unknown");
      const model = clean(body.model, 80, "Android device");
      const androidVersion = clean(body.android_version, 30, "Unknown");
      const sdkInt = Number(body.sdk_int);
      const appVersion = clean(body.app_version, 20, "Unknown");
      const appVersionCode = Number(body.app_version_code);
      const primaryAbi = clean(body.primary_abi, 60, "Unknown");
      if (!Number.isInteger(sdkInt) || sdkInt < 1 || sdkInt > 100 ||
          !Number.isInteger(appVersionCode) || appVersionCode < 1 || appVersionCode > 2147483647) {
        return reply({ error: "Invalid device version information." }, 400);
      }
      const { error } = await admin.from("device_directory").upsert({
        installation_id: installationId, manufacturer, model,
        android_version: androidVersion, sdk_int: sdkInt,
        app_version: appVersion, app_version_code: appVersionCode,
        primary_abi: primaryAbi, last_seen: new Date().toISOString(),
      }, { onConflict: "installation_id" });
      if (error) throw error;
      return reply({ ok: true, registered: true });
    }

    if (action === "list") {
      const { data, error } = await admin.rpc("grimy_device_community_stats");
      if (error) throw error;
      const devices = (data ?? []).map((row: any) => ({
        manufacturer: clean(row.manufacturer, 60, "Unknown"),
        model: clean(row.model, 80, "Android device"),
        device_count: Number(row.device_count) || 0,
        platform: "Android",
      }));
      return reply({
        ok: true,
        active_window_days: 90,
        total_devices: devices.reduce((sum: number, row: any) => sum + row.device_count, 0),
        device_models: devices,
        privacy: "Only aggregate device-model counts are public. No account names, emails, IMEI, serial numbers, or installation identifiers are returned.",
      });
    }
    return reply({ error: "Unsupported action." }, 400);
  } catch (error) {
    console.error("grimy-device-community error", error);
    return reply({ error: error instanceof Error ? error.message : "Unexpected server error." }, 500);
  }
});