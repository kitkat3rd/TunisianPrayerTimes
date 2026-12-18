import { check } from './validation.mjs';

const encode = (bytes) =>
  btoa(String.fromCharCode(...bytes))
    .replaceAll('+', '-')
    .replaceAll('/', '_')
    .replaceAll('=', '');
const utf8 = new TextEncoder();
export function subscriptionEndpoint(value) {
  check(typeof value === 'string' && value.length <= 2048);
  const url = new URL(value);
  check(
    url.protocol === 'https:' &&
      !url.port &&
      !url.username &&
      !url.password &&
      !url.hash,
  );
  const hosts = [
    'fcm.googleapis.com',
    'push.services.mozilla.com',
    'notify.windows.com',
    'push.apple.com',
  ];
  check(
    hosts.some(
      (host) => url.hostname === host || url.hostname.endsWith('.' + host),
    ),
  );
  return url.href;
}
// Empty Web Push messages need no client encryption key. The private dashboard supplies the details.
export async function sendPush(endpoint, privateJwk) {
  const jwk = JSON.parse(privateJwk);
  const raw = (values) =>
    Uint8Array.from(
      atob(values.replaceAll('-', '+').replaceAll('_', '/')),
      (c) => c.charCodeAt(0),
    );
  const publicKey = encode(Uint8Array.from([4, ...raw(jwk.x), ...raw(jwk.y)]));
  const head = encode(
    utf8.encode(JSON.stringify({ typ: 'JWT', alg: 'ES256' })),
  );
  const payload = encode(
    utf8.encode(
      JSON.stringify({
        aud: new URL(endpoint).origin,
        exp: Math.floor(Date.now() / 1000) + 3600,
        sub: 'https://mosque-silencing-reports.pages.dev/dashboard',
      }),
    ),
  );
  const key = await crypto.subtle.importKey(
    'jwk',
    jwk,
    { name: 'ECDSA', namedCurve: 'P-256' },
    false,
    ['sign'],
  );
  const sig = await crypto.subtle.sign(
    { name: 'ECDSA', hash: 'SHA-256' },
    key,
    utf8.encode(head + '.' + payload),
  );
  return fetch(endpoint, {
    method: 'POST',
    redirect: 'error',
    headers: {
      TTL: '3600',
      Urgency: 'high',
      Authorization:
        'vapid t=' +
        head +
        '.' +
        payload +
        '.' +
        encode(new Uint8Array(sig)) +
        ', k=' +
        publicKey,
    },
  });
}
export const serviceWorker = `
self.addEventListener('push', event => event.waitUntil(self.registration.showNotification('Mosque silence needs review', {
  body:'A mosque rule passed its release deadline. Open the private rollout dashboard.',tag:'mosque-release-overdue'
})));
self.addEventListener('notificationclick', event => {event.notification.close();event.waitUntil(clients.openWindow('/dashboard'));});
`;
