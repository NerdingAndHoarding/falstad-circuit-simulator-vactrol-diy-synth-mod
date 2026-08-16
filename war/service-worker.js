/* Offline cache for the Nerding and Hoarding CircuitJS fork. */
const CACHE_NAME = 'falstad-synth-mod-v0.1.0-beta.1';
const APP_SHELL = [
  './', './index.html', './circuitjs.html', './showcase.css',
  './circuitjs1/circuitjs1.nocache.js', './lz-string.min.js',
  './manifest.json', './icon128.png'
];

self.addEventListener('install', (event) => {
  event.waitUntil(caches.open(CACHE_NAME).then((cache) => cache.addAll(APP_SHELL)));
});

self.addEventListener('activate', (event) => {
  event.waitUntil(caches.keys().then((names) => Promise.all(
    names.filter((name) => name !== CACHE_NAME).map((name) => caches.delete(name))
  )));
});

self.addEventListener('fetch', (event) => {
  if (event.request.method !== 'GET') return;
  event.respondWith(fetch(event.request).then((response) => {
    if (response.ok && new URL(event.request.url).origin === self.location.origin) {
      const copy = response.clone();
      caches.open(CACHE_NAME).then((cache) => cache.put(event.request, copy));
    }
    return response;
  }).catch(() => caches.match(event.request)));
});
