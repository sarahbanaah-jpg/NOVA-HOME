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