const { onCall, onRequest, HttpsError } = require("firebase-functions/v2/https");
const { defineSecret } = require("firebase-functions/params");
const admin = require("firebase-admin");
admin.initializeApp();
const db = admin.firestore();
const releaseSecret = defineSecret("RELEASE_WEBHOOK_SECRET");
const ADMIN_EMAIL = "leonelsquare7@gmail.com";

function assertAdmin(request) {
  const auth = request.auth;
  if (!auth || String(auth.token.email || "").toLowerCase() !== ADMIN_EMAIL
      || auth.token.email_verified !== true) {
    throw new HttpsError("permission-denied", "Only the verified notification administrator may send announcements.");
  }
}
async function getAllDevices() {
  const snapshot = await db.collectionGroup("devices").get();
  return snapshot.docs.map(ref => ({ ref, token: ref.get("token") }))
    .filter(item => typeof item.token === "string" && item.token.length > 20);
}
async function deliver(devices, title, body, target) {
  let sent = 0, failed = 0;
  for (let i = 0; i < devices.length; i += 500) {
    const batch = devices.slice(i, i + 500);
    if (!batch.length) continue;
    const result = await admin.messaging().sendEachForMulticast({
      tokens: batch.map(item => item.token),
      notification: { title, body },
      data: { title, body, target: target || "home" },
      android: { priority: "high", notification: { channelId: "nexora_announcements", sound: "default" } }
    });
    sent += result.successCount;
    failed += result.failureCount;
    const removals = [];
    result.responses.forEach((response, index) => {
      const code = response.error && response.error.code;
      if (!response.success && (code === "messaging/registration-token-not-registered" || code === "messaging/invalid-registration-token")) {
        removals.push(batch[index].ref.delete());
      }
    });
    await Promise.all(removals);
  }
  return { sent, failed };
}
exports.sendAdminAnnouncement = onCall({ region: "us-central1" }, async request => {
  assertAdmin(request);
  const title = String(request.data && request.data.title || "").trim();
  const body = String(request.data && request.data.body || "").trim();
  const target = request.data && request.data.target === "selected" ? "selected" : "all";
  if (title.length < 3 || title.length > 80 || body.length < 1 || body.length > 500) {
    throw new HttpsError("invalid-argument", "Title must be 3–80 characters and body 1–500 characters.");
  }
  let devices = [];
  if (target === "selected") {
    const ids = Array.isArray(request.data.userIds) ? [...new Set(request.data.userIds.map(String))] : [];
    if (ids.length < 1 || ids.length > 500) throw new HttpsError("invalid-argument", "Provide 1–500 recipient user IDs.");
    for (const uid of ids) {
      const snapshot = await db.collection("users").doc(uid).collection("devices").get();
      snapshot.docs.forEach(ref => devices.push({ ref, token: ref.get("token") }));
    }
  } else devices = await getAllDevices();
  devices = devices.filter(item => typeof item.token === "string" && item.token.length > 20);
  const result = await deliver(devices, title, body, "home");
  await db.collection("admin_notifications").add({
    title, body, target, recipientCount: devices.length, sent: result.sent, failed: result.failed,
    createdAt: admin.firestore.FieldValue.serverTimestamp(), createdBy: request.auth.uid
  });
  return { recipientCount: devices.length, ...result };
});

const SUPABASE_URL = "https://grdiscsxmmhlyoaxjnko.supabase.co";
const SUPABASE_ANON_KEY = "sb_publishable_54Sme7i-L4s-m6wVwa0XCA_Se_XeUoI";

async function requireSupabaseAdmin(req, res) {
  const header = req.get("authorization") || "";
  const match = header.match(/^Bearer (.+)$/i);
  if (!match) { res.status(401).json({ error: "Missing administrator session." }); return false; }
  try {
    const response = await fetch(SUPABASE_URL + "/auth/v1/user", {
      method: "GET",
      headers: { apikey: SUPABASE_ANON_KEY, Authorization: "Bearer " + match[1] }
    });
    if (!response.ok) { res.status(401).json({ error: "Administrator session is invalid or expired." }); return false; }
    const user = await response.json();
    const verified = Boolean(user.email_confirmed_at || user.confirmed_at);
    if (String(user.email || "").toLowerCase() !== ADMIN_EMAIL || !verified) {
      res.status(403).json({ error: "Only the verified NEXORA administrator may use notification administration." });
      return false;
    }
    req.nexoraAdmin = user;
    return true;
  } catch (error) {
    console.error("Supabase administrator validation failed", error);
    res.status(503).json({ error: "Unable to validate administrator session. Try again." });
    return false;
  }
}

function setAdminHttpHeaders(res) {
  res.set("Cache-Control", "no-store");
  res.set("Content-Type", "application/json");
}

exports.sendAdminAnnouncementSupabase = onRequest({ region: "us-central1", timeoutSeconds: 300 }, async (req, res) => {
  setAdminHttpHeaders(res);
  if (req.method !== "POST") { res.set("Allow", "POST").status(405).json({ error: "Method not allowed." }); return; }
  if (!await requireSupabaseAdmin(req, res)) return;
  try {
    const title = String(req.body && req.body.title || "").trim();
    const body = String(req.body && req.body.body || "").trim();
    const target = req.body && req.body.target === "selected" ? "selected" : "all";
    if (title.length < 3 || title.length > 80 || body.length < 1 || body.length > 500) {
      res.status(400).json({ error: "Title must be 3–80 characters and message 1–500 characters." }); return;
    }
    let devices = [];
    if (target === "selected") {
      const ids = Array.isArray(req.body.userIds) ? [...new Set(req.body.userIds.map(String))] : [];
      if (ids.length < 1 || ids.length > 500) { res.status(400).json({ error: "Provide 1–500 recipient user IDs." }); return; }
      for (const uid of ids) {
        const snapshot = await db.collection("users").doc(uid).collection("devices").get();
        snapshot.docs.forEach(ref => devices.push({ ref, token: ref.get("token") }));
      }
    } else devices = await getAllDevices();
    devices = devices.filter(item => typeof item.token === "string" && item.token.length > 20);
    const result = await deliver(devices, title, body, "home");
    await db.collection("admin_notifications").add({
      title, body, target, recipientCount: devices.length, sent: result.sent, failed: result.failed,
      createdAt: admin.firestore.FieldValue.serverTimestamp(), createdBy: req.nexoraAdmin.id,
      createdByEmail: ADMIN_EMAIL
    });
    res.status(200).json({ recipientCount: devices.length, ...result });
  } catch (error) {
    console.error("Supabase admin announcement failed", error);
    res.status(500).json({ error: "Notification could not be sent. Please try again." });
  }
});

exports.getAdminNotificationsSupabase = onRequest({ region: "us-central1" }, async (req, res) => {
  setAdminHttpHeaders(res);
  if (req.method !== "GET") { res.set("Allow", "GET").status(405).json({ error: "Method not allowed." }); return; }
  if (!await requireSupabaseAdmin(req, res)) return;
  try {
    const snapshot = await db.collection("admin_notifications")
      .orderBy("createdAt", "desc").limit(30).get();
    const notifications = snapshot.docs.map(doc => {
      const data = doc.data();
      return {
        id: doc.id, title: data.title || "", body: data.body || "",
        sent: Number(data.sent || 0), failed: Number(data.failed || 0),
        target: data.target || "all",
        createdAt: data.createdAt && data.createdAt.toDate ? data.createdAt.toDate().toISOString() : null
      };
    });
    res.status(200).json({ notifications });
  } catch (error) {
    console.error("Supabase admin notification history failed", error);
    res.status(500).json({ error: "Notification history is temporarily unavailable." });
  }
});

exports.announceRelease = onRequest({ region: "us-central1", secrets: [releaseSecret] }, async (req, res) => {
  if (req.method !== "POST") { res.status(405).send("Method not allowed"); return; }
  const secret = releaseSecret.value();
  if (!secret || req.get("authorization") !== "Bearer " + secret) { res.status(401).send("Unauthorized"); return; }
  const version = String(req.body && req.body.version || "").trim();
  const releaseUrl = String(req.body && req.body.releaseUrl || "").trim();
  if (!/^\d+\.\d+\.\d+$/.test(version)) { res.status(400).send("Invalid version"); return; }
  const devices = await getAllDevices();
  const result = await deliver(devices, "NEXORA " + version + " is available",
    "A new official release is ready. Open NEXORA and check for updates.", "updates");
  await db.collection("admin_notifications").add({
    title: "NEXORA " + version + " released", body: "A new official release is ready.",
    target: "all", recipientCount: devices.length, sent: result.sent, failed: result.failed,
    releaseUrl, createdAt: admin.firestore.FieldValue.serverTimestamp(), source: "github_release"
  });
  res.json({ recipientCount: devices.length, ...result });
});