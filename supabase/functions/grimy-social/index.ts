import { createClient } from "npm:@supabase/supabase-js@2";

const cors = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
  "Content-Type": "application/json",
};
const reply = (body: unknown, status = 200) =>
  new Response(JSON.stringify(body), { status, headers: cors });

Deno.serve(async (req: Request) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: cors });
  if (req.method !== "POST") return reply({ error: "POST required" }, 405);
  const url = Deno.env.get("SUPABASE_URL");
  const serviceKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
  if (!url || !serviceKey) return reply({ error: "Service unavailable." }, 503);
  const authHeader = req.headers.get("Authorization") || "";
  const jwt = authHeader.startsWith("Bearer ") ? authHeader.slice(7) : "";
  if (!jwt) return reply({ error: "Sign in required." }, 401);
  try {
    const authClient = createClient(url, Deno.env.get("SUPABASE_ANON_KEY") || "", {
      auth: { persistSession: false, autoRefreshToken: false },
    });
    const { data: { user }, error: authError } = await authClient.auth.getUser(jwt);
    if (authError || !user) return reply({ error: "Session is invalid or expired." }, 401);

    const admin = createClient(url, serviceKey, {
      auth: { persistSession: false, autoRefreshToken: false },
    });
    const body = await req.json();
    const id = String(body.id || "");
    if (!/^[0-9a-f-]{36}$/i.test(id)) return reply({ error: "Invalid item identifier." }, 400);

    if (body.action === "accept_friend_request") {
      const { data, error } = await admin.from("grimy_friendships")
        .update({ status: "accepted" })
        .eq("id", id).eq("addressee_id", user.id).eq("status", "pending")
        .select("id").maybeSingle();
      if (error) throw error;
      if (!data) return reply({ error: "Request not found or already handled." }, 404);
      return reply({ ok: true });
    }
    if (body.action === "mark_notification_read") {
      const { data, error } = await admin.from("grimy_notifications")
        .update({ read_at: new Date().toISOString() })
        .eq("id", id).eq("user_id", user.id)
        .select("id").maybeSingle();
      if (error) throw error;
      if (!data) return reply({ error: "Notification not found." }, 404);
      return reply({ ok: true });
    }
    return reply({ error: "Unsupported action." }, 400);
  } catch (error) {
    console.error("grimy-social error", error);
    return reply({ error: "Social action failed." }, 500);
  }
});
