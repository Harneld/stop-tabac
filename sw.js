// Garde l'appli en mémoire sur le téléphone : elle s'ouvre sans Internet,
// et ne contacte le serveur que pour chercher une mise à jour, au plus toutes les 3 heures.
// Change VERSION à chaque mise à jour pour repartir d'une mémoire propre.
var VERSION = "stoptabac-8";
var FILES = ["./", "index.html", "manifest.webmanifest", "icon-192.png", "icon-512.png", "apple-touch-icon.png"];
var CHECK_KEY = "./__derniere-verification";
var CHECK_EVERY = 3 * 60 * 60 * 1000;   // au plus une vérification toutes les 3 heures

self.addEventListener("install", function (e) {
  e.waitUntil(caches.open(VERSION).then(function (c) { return c.addAll(FILES); }).then(function () { return self.skipWaiting(); }));
});

self.addEventListener("activate", function (e) {
  e.waitUntil(caches.keys().then(function (keys) {
    return Promise.all(keys.filter(function (k) { return k !== VERSION; }).map(function (k) { return caches.delete(k); }));
  }).then(function () { return self.clients.claim(); }));
});

// Recharge les fichiers de l'appli depuis le serveur si la dernière vérification date de plus d'un jour.
function refreshIfStale(cache) {
  return cache.match(CHECK_KEY).then(function (r) { return r ? r.text() : "0"; }).then(function (t) {
    if (Date.now() - Number(t) < CHECK_EVERY) return;
    return cache.put(CHECK_KEY, new Response(String(Date.now()))).then(function () {
      return Promise.all(FILES.map(function (f) {
        return fetch(f, { cache: "no-cache" }).then(function (r) { if (r.ok) return cache.put(f, r); }).catch(function () {});
      }));
    });
  });
}

// Mémoire d'abord : rien ne part sur Internet à l'ouverture, sauf la vérification quotidienne.
self.addEventListener("fetch", function (e) {
  if (e.request.method !== "GET" || new URL(e.request.url).origin !== location.origin) return;
  e.respondWith(caches.open(VERSION).then(function (cache) {
    return cache.match(e.request, { ignoreSearch: true }).then(function (hit) {
      if (hit) {
        if (e.request.mode === "navigate") e.waitUntil(refreshIfStale(cache));
        return hit;
      }
      return fetch(e.request).then(function (r) {
        if (r.ok) cache.put(e.request, r.clone());
        return r;
      }).catch(function () { return cache.match("index.html"); });
    });
  }));
});
