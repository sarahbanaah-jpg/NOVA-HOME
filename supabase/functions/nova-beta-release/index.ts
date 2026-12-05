import { createClient } from "npm:@supabase/supabase-js@2";

const headers = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
  "Content-Type": "application/json",
  "Cache-Control": "no-store",
};
const reply = (body: unknown, status = 200) =>
  new Response(JSON.stringify(body), { status, headers });

async function cohortBucket(deviceHash: string, releaseId: string): Promise<number> {
  const input = new TextEncoder().encode(deviceHash + ":" + releaseId);
  const digest = await crypto.subtle.digest("SHA-256", input);
  return new DataView(digest).getUint32(0, false) % 100;
}

Deno.serve(async (req: Request) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers });
  if (req.method !== "POST") return reply({ error: "POST required" }, 405);
  try {
    const authHeader = req.headers.get("Authorization") ?? "";
    const token = authHeader.startsWith("Bearer ") ? authHeader.slice(7) : "";
    if (!token) return reply({ error: "Sign in is required." }, 401);

    const url = Deno.env.get("SUPABASE_URL");
    const anonKey = Deno.env.get("SUPABASE_ANON_KEY");
    const serviceKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
    if (!url || !anonKey || !serviceKey) return reply({ error: "Beta update service is temporarily unavailable." }, 503);

    const auth = createClient(url, anonKey, { auth: { persistSession: false, autoRefreshToken: false } });
    const { data: authData, error: authError } = await auth.auth.getUser(token);
    const user = authData?.user;
    if (authError || !user?.email || !user.email_confirmed_at) return reply({ error: "A confirmed account is required." }, 401);

    const admin = createClient(url, serviceKey, { auth: { persistSession: false, autoRefreshToken: false } });
    const body = await req.json();
    const deviceHash = String(body.device_hash ?? "");
    const packageId = String(body.package_id ?? "");
    const currentVersionCode = Number(body.current_version_code ?? 0);
    if (!/^[a-f0-9]{64}$/i.test(deviceHash) || packageId !== "com.novahome.launcher" ||
        !Number.isSafeInteger(currentVersionCode) || currentVersionCode < 0) {
      return reply({ error: "Invalid installation metadata." }, 400);
    }

    const { data: adminRow, error: adminError } = await admin.from("nova_beta_admins")
      .select("email").eq("email", user.email.toLowerCase()).maybeSingle();
    if (adminError) throw adminError;

    if (!adminRow) {
      const { data: license, error: licenseError } = await admin.from("nova_beta_licenses")
        .select("status, expires_at").eq("user_id", user.id).maybeSingle();
      if (licenseError) throw licenseError;
      if (!license || license.status !== "approved") return reply({ allowed: false, status: license?.status ?? "not_approved" }, 403);
      if (license.expires_at && new Date(license.expires_at).getTime() <= Date.now()) {
        await admin.from("nova_beta_licenses").update({ status: "expired", updated_at: new Date().toISOString() }).eq("user_id", user.id);
        return reply({ allowed: false, status: "expired" }, 403);
      }
      const { data: device, error: deviceError } = await admin.from("nova_beta_devices")
        .select("id").eq("user_id", user.id).eq("device_hash", deviceHash).maybeSingle();
      if (deviceError) throw deviceError;
      if (!device) return reply({ allowed: false, status: "device_not_approved" }, 403);
      await admin.from("nova_beta_devices").update({ last_seen: new Date().toISOString() })
        .eq("user_id", user.id).eq("device_hash", deviceHash);
    }

    const { data: release, error: releaseError } = await admin.from("nova_beta_releases")
      .select("id, version_name, version_code, package_id, storage_path, sha256, signing_cert_sha256, release_notes, rollout_percent")
      .eq("channel", "beta").eq("enabled", true).order("version_code", { ascending: false }).limit(1).maybeSingle();
    if (releaseError) throw releaseError;
    if (!release) return reply({ allowed: true, update_available: false, status: "no_beta_release" });
    if (release.package_id !== packageId || release.version_code <= currentVersionCode) {
      return reply({ allowed: true, update_available: false, status: "no_newer_beta" });
    }

    const bucket = await cohortBucket(deviceHash, release.id);
    if (bucket >= release.rollout_percent) return reply({ allowed: true, update_available: false, status: "outside_rollout_cohort" });

    const { data: signed, error: signedError } = await admin.storage.from("grimy-beta-apks")
      .createSignedUrl(release.storage_path, 60);
    if (signedError || !signed?.signedUrl) {
      console.error("Private beta APK signing failed:", signedError?.message ?? "missing signed URL");
      return reply({ error: "The beta package is not available. Please contact the developer." }, 503);
    }

    await admin.from("nova_beta_audit").insert({
      user_id: user.id, actor_user_id: user.id, action: "beta_download_authorized",
      details: { release_id: release.id, version_code: release.version_code, cohort: bucket },
    });
    return reply({
      allowed: true, update_available: true, channel: "beta",
      version_name: release.version_name, version_code: release.version_code,
      package_id: release.package_id, sha256: release.sha256.toLowerCase(),
      signing_cert_sha256: release.signing_cert_sha256.toLowerCase(),
      release_notes: release.release_notes, download_url: signed.signedUrl, url_expires_in: 60,
    });
  } catch (error) {
    console.error("nova-beta-release error:", error);
    return reply({ error: "Beta update authorization failed safely. Please retry later." }, 500);
  }
});
