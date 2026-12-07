const CACHE_NAME = 'iunis-eats-v1';
const ASSETS_TO_CACHE = [
    '/css/app.css',
    '/images/logo-iunis-eats.png'
];

self.addEventListener('install', (event) => {
    event.waitUntil(
        caches.open(CACHE_NAME).then((cache) => {
            return cache.addAll(ASSETS_TO_CACHE);
        })
    );
});

self.addEventListener('fetch', (event) => {
    // Solo interceptar recursos estáticos
    if (event.request.url.includes('/css/') || event.request.url.includes('/images/')) {
        event.respondWith(
            caches.match(event.request).then((response) => {
                return response || fetch(event.request);
            })
        );
    } else {
        // Para HTML o peticiones a base de datos, solo dejar pasar a la red.
        // Si no hay red, avisar limpiamente.
        event.respondWith(
            fetch(event.request).catch(() => {
                return new Response("Sin conexión a internet", {
                    status: 503,
                    statusText: "Service Unavailable"
                });
            })
        );
    }
});
// Escuchar el evento push desde el servidor
self.addEventListener('push', event => {
    const data = event.data ? event.data.text() : 'Nueva notificación de IUNIS Eats';

    const options = {
        body: data,
        icon: '/images/logo-iunis-eats.png',
        badge: '/images/logo-iunis-eats.png',
        vibrate: [200, 100, 200],
        data: { url: '/mis-pedidos' } // Al hacer clic, irá a sus pedidos
    };

    event.waitUntil(
        self.registration.showNotification('IUNIS Eats', options)
    );
});

// Al hacer clic en la notificación, abrir la app
self.addEventListener('notificationclick', event => {
    event.notification.close();
    event.waitUntil(
        clients.openWindow(event.notification.data.url)
    );
});