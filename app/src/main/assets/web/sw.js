const CACHE_NAME = 'qocho-old-uyghur-pwa-v1.1.0';
const PRECACHE_ASSETS = [
  './',
  './index.html',
  './old_uyghur_text_editor.html',
  './styles.css',
  './engine.js',
  './app.js',
  './manifest.webmanifest',
  './fonts/QochoOldUyghur-Regular.ttf',
  './fonts/NotoSerifOldUyghur-Regular.ttf',
  './icons/icon-192.png',
  './icons/icon-512.png',
  '../layouts/old_uyghur.json',
  '../layouts/old_uyghur_qwerty.json'
];

self.addEventListener('install', (event) => {
  event.waitUntil(
    caches.open(CACHE_NAME)
      .then((cache) => cache.addAll(PRECACHE_ASSETS))
      .then(() => self.skipWaiting())
  );
});

self.addEventListener('activate', (event) => {
  event.waitUntil(
    caches.keys()
      .then((keys) => Promise.all(
        keys.filter((k) => k !== CACHE_NAME).map((k) => caches.delete(k))
      ))
      .then(() => self.clients.claim())
  );
});

self.addEventListener('fetch', (event) => {
  if (event.request.method !== 'GET') return;
  event.respondWith(
    caches.match(event.request).then((cached) => {
      if (cached) return cached;
      return fetch(event.request).then((response) => {
        if (response && response.status === 200) {
          const clone = response.clone();
          caches.open(CACHE_NAME).then((cache) => cache.put(event.request, clone));
        }
        return response;
      }).catch(() => caches.match('./index.html'));
    })
  );
});
