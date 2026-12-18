const CACHE = "nexora-chat-static-v1";
const ASSETS = ["./", "./index.html", "./styles.css", "./app.js", "./manifest.webmanifest", "./favicon.svg"];
self.addEventListener("install", event => {
  event.waitUntil(caches.open(CACHE).then(cache => cache.addAll(ASSETS)).then(() => self.skipWaiting()));
});
self.addEventListener("activate", event => {
  event.waitUntil(caches.keys().then(keys => Promise.all(keys.filter(key => key !== CACHE).map(key => caches.delete(key)))).then(() => self.clients.claim()));
});
self.addEventListener("fetch", event => {
  const url = new URL(event.request.url);
  if (event.request.method !== "GET" || url.origin !== self.location.origin) return;
  event.respondWith(caches.match(event.request).then(cached => cached || fetch(event.request).then(response => {
    if (response.ok) { const copy=response.clone(); caches.open(CACHE).then(cache=>cache.put(event.request,copy)); }
    return response;
  }).catch(()=>caches.match("./index.html"))));
});
self.addEventListener("push", event => {
  let payload = {};
  try { payload = event.data ? event.data.json() : {}; } catch { payload = { body: event.data?.text() || "You have a new message." }; }
  event.waitUntil(self.registration.showNotification(payload.title || "NEXORA Chat", {
    body: payload.body || "You have a new message.",
    icon: "./favicon.svg",
    badge: "./favicon.svg",
    data: { url: payload.url || "./" },
    tag: payload.tag || "nexora-chat-push"
  }));
});
self.addEventListener("notificationclick", event => {
  event.notification.close();
  event.waitUntil(clients.matchAll({ type:"window", includeUncontrolled:true }).then(windows => {
    for (const client of windows) if ("focus" in client) { client.navigate(event.notification.data?.url || "./"); return client.focus(); }
    return clients.openWindow(event.notification.data?.url || "./");
  }));
});
