// Minimal service worker: only exists to satisfy PWA/TWA installability
// criteria. The app is fully server-rendered and session-based, so we
// deliberately do NOT cache pages or API/server-action requests — only a
// handful of static, content-hashed-by-name icon assets get a cache-first
// strategy. Everything else passes straight through to the network.
const CACHE_NAME = "bookamigo-static-v1";
const PRECACHE_URLS = ["/icon-192.png", "/icon-512.png", "/logo-icon.png"];

self.addEventListener("install", (event) => {
  event.waitUntil(
    caches.open(CACHE_NAME).then((cache) => cache.addAll(PRECACHE_URLS))
  );
  self.skipWaiting();
});

self.addEventListener("activate", (event) => {
  event.waitUntil(
    caches
      .keys()
      .then((keys) =>
        Promise.all(keys.filter((key) => key !== CACHE_NAME).map((key) => caches.delete(key)))
      )
  );
  self.clients.claim();
});

self.addEventListener("fetch", (event) => {
  const url = new URL(event.request.url);
  if (event.request.method !== "GET" || !PRECACHE_URLS.includes(url.pathname)) {
    return;
  }

  event.respondWith(
    caches.match(event.request).then((cached) => cached ?? fetch(event.request))
  );
});
