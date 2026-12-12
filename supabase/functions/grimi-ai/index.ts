import { createClient } from "npm:@supabase/supabase-js@2";

const cors = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, apikey, content-type, x-client-info",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
  "Content-Type": "application/json",
};
const reply = (body: unknown, status = 200) =>
  new Response(JSON.stringify(body), { status, headers: cors });

function readKeyMap(name: string): Record<string, string> {
  try { return JSON.parse(Deno.env.get(name) ?? "{}"); } catch { return {}; }
}

Deno.serve(async (req: Request) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: cors });
  if (req.method !== "POST") return reply({ error: "POST required" }, 405);

  try {
    const publishableKeys = readKeyMap("SUPABASE_PUBLISHABLE_KEYS");
    const accepted = [publishableKeys.default ?? "", Deno.env.get("SUPABASE_ANON_KEY") ?? "", "sb_publishable_54Sme7i-L4s-m6wVwa0XCA_Se_XeUoI"].filter(Boolean);
    if (!accepted.includes(req.headers.get("apikey") ?? "")) return reply({ error: "Invalid app key." }, 401);

    const groqKey = Deno.env.get("GROQ_API_KEY");
    if (!groqKey) return reply({ error: "GRIMI AI is not configured yet. Please try again later." }, 503);

    const url = Deno.env.get("SUPABASE_URL");
    const secretKeys = readKeyMap("SUPABASE_SECRET_KEYS");
    const serviceKey = secretKeys.default ?? Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
    if (!url || !serviceKey) return reply({ error: "AI service is not configured." }, 503);

    const body = await req.json();
    const deviceId = String(body.device_id ?? "");
    if (!/^[0-9a-f]{8}-[0-9a-f]{4}-[1-8][0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$/i.test(deviceId)) {
      return reply({ error: "Invalid device identifier." }, 400);
    }
    if (!Array.isArray(body.messages) || body.messages.length < 1 || body.messages.length > 12) {
      return reply({ error: "Send between 1 and 12 chat messages." }, 400);
    }
    const messages = body.messages.map((m: any) => {
      const role = m?.role;
      const content = typeof m?.content === "string" ? m.content.trim().slice(0, 4000) : "";
      if (!["user", "assistant"].includes(role) || !content) throw new Error("Invalid chat message.");
      return { role, content };
    });
    if (messages[messages.length - 1].role !== "user") return reply({ error: "The last message must be from the user." }, 400);

    const digest = await crypto.subtle.digest("SHA-256", new TextEncoder().encode(deviceId.toLowerCase()));
    const deviceHash = Array.from(new Uint8Array(digest)).map(b => b.toString(16).padStart(2, "0")).join("");
    // Nova Home uses guest access. Derive a stable pseudonymous quota identity from
    // the hashed installation ID; no account or signup is required.
    const quotaUserId = `${deviceHash.slice(0, 8)}-${deviceHash.slice(8, 12)}-${deviceHash.slice(12, 16)}-${deviceHash.slice(16, 20)}-${deviceHash.slice(20, 32)}`;
    const admin = createClient(url, serviceKey, { auth: { persistSession: false, autoRefreshToken: false } });
    const { data: quota, error: quotaError } = await admin.rpc("take_grimi_ai_quota", { p_device_hash: deviceHash, p_user_id: quotaUserId });
    if (quotaError) throw quotaError;
    const allowance = Array.isArray(quota) ? quota[0] : quota;
    if (!allowance?.allowed) {
      return reply({
        error: allowance?.device_remaining === 0
          ? "This device has used its 10 daily GRIMI AI requests."
          : "Your daily GRIMI AI account, device, or shared quota has been reached. Try again tomorrow.",
        device_remaining: allowance?.device_remaining ?? 0,
        global_remaining: allowance?.global_remaining ?? 0,
        bonus_available: allowance?.bonus_available ?? false,
      }, 429);
    }

    const upstream = await fetch("https://api.groq.com/openai/v1/chat/completions", {
      method: "POST",
      headers: { "Authorization": `Bearer ${groqKey}`, "Content-Type": "application/json" },
      body: JSON.stringify({
        model: "openai/gpt-oss-20b",
        messages: [
          { role: "system", content: "You are GRIMI AI, the conversational assistant built into GRIMY MOVIES inside NOVA HOME. Be accurate, natural, warm, direct, and useful. Understand follow-up questions using the supplied conversation. Start with the answer; avoid canned greetings unless appropriate. Use clear Markdown headings, short paragraphs, numbered steps, and bullets when they improve readability. Never begin a response with a horizontal rule, repeated dashes, or decorative separators. Do not emit raw table separator rows; use a concise list if a table would be awkward on a phone. Format code inside fenced code blocks. Do not claim to browse the live web, inspect files, generate media, or control the phone unless the app has actually provided that tool and its result. You may explain how to perform phone actions, but never claim to have changed device settings, sent messages, made calls, or accessed private data. Ask for confirmation before consequential actions. Be transparent about uncertainty and limitations. You are not a substitute for emergency services." },
          ...messages,
        ],
        temperature: 0.6,
        max_completion_tokens: 700,
      }),
    });
    const result = await upstream.json().catch(() => ({}));
    if (!upstream.ok) {
      console.error("Groq request failed", upstream.status, result?.error?.type ?? "upstream_error");
      return reply({ error: upstream.status === 429 ? "The AI provider is busy. Try again shortly." : "GRIMI AI could not respond right now." }, 502);
    }
    const answer = result?.choices?.[0]?.message?.content;
    if (typeof answer !== "string" || !answer.trim()) return reply({ error: "GRIMI AI returned an empty response." }, 502);
    return reply({ answer: answer.trim(), device_remaining: allowance.device_remaining, global_remaining: allowance.global_remaining, bonus_available: allowance.bonus_available ?? false });
  } catch (error) {
    console.error("grimi-ai error", error instanceof Error ? error.message : "unknown");
    return reply({ error: "GRIMI AI encountered a server error." }, 500);
  }
});