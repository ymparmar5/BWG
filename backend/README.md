# Focus API

Node.js 20+, TypeScript, Express, Socket.IO and PostgreSQL/Prisma backend for the Focus Android app (`com.example.focus`). Public identity is a backend-generated pseudonymous handle; journals, private notes, app lists and screen-time data are never exposed through community endpoints. Chat is text-only.

## Run locally

1. Copy `.env.example` to `.env` and set unique secrets before exposing the service.
2. Start a local PostgreSQL instance and set `DATABASE_URL` in `.env`.
3. Run `npm install`, `npm run db:deploy`, `npm run db:seed`, then `npm run dev`.
4. Open `http://localhost:3000/docs`; health is at `/health`.

Use `npm test` and `npm run build` to validate. Set `BILLING_PLANS_JSON` to a JSON array with plan `id`, `name`, `priceLabel`, optional `subtitle`, and `durationDays` values to configure plans; rerun `npm run db:seed` to persist them. For production, set `NODE_ENV=production`, use separate strong JWT/admin/backup keys, restrict CORS, terminate TLS at a trusted proxy, run `npm run db:deploy`, then `npm start`. Do not use mock billing in production.

`MockDevVerifier` only accepts `mock_dev` purchases whose token begins `dev_`, and is disabled in production. `PlayBillingVerifier` deliberately fails closed until Google Play Developer API credentials and product mapping are configured. Never grant a subscription based only on a client-supplied purchase token.

Firebase push is disabled when `FIREBASE_SERVICE_ACCOUNT_JSON` is empty. When configured, it must be a Firebase service-account JSON object. The service sends generic new-message notifications only; it does not include chat text in push payloads.

## Android integration checklist

- Add `INTERNET` permission and use HTTPS in release builds. Configure Retrofit with base URL `https://<api-host>/`, JSON content type, and an OkHttp interceptor that adds `Authorization: Bearer <accessToken>` to authenticated calls.
- Register with `POST api/auth/register` using `{"email":"person@example.com","password":"a-long-passphrase"}`. Login returns `{"accessToken":"…","refreshToken":"…","user":{"id":"…","username":null}}`. Keep both tokens in Android Keystore-backed storage; do not log them. Send `POST api/auth/refresh` with `{"refreshToken":"…"}` before access-token expiry and atomically replace both saved tokens. Logout posts the refresh token.
- After Play Billing reports a purchase, send its **server-verifiable** token to `POST api/billing/verify` as `{"provider":"play_billing","planId":"monthly","purchaseToken":"…"}`. The response has the exact `SubscriptionEngine.SubscriptionState` shape: `{"paid":true,"planId":"monthly","planName":"Monthly","username":"calm_falcon_4821","purchasedAtMs":1766966400000,"expiresAtMs":1769558400000,"source":"play_billing"}`. `expiresAtMs:0` denotes lifetime. Read it again from `GET api/billing/status`; never change a previously assigned username on renewal.
- Fetch plans from `GET api/billing/plans`; defaults are Monthly `₹149 / 30d`, Yearly `₹999 / 365d`, Lifetime `₹2,499 / never expires`.
- Submit point events to `POST api/points/sync` with a stable UUID `clientEventId`, one of the documented `actionKey` values, today's UTC `dayKey` (`yyyy-MM-dd`), and optional `pointsRequested`. The server ignores requested points, enforces caps, and awards its own values.
- Use `GET api/users/{username}/profile` and `GET api/gratitude/feed` for public community content only. Private Gratitude Wins are omitted from feed/profile. A cheer is toggled by `POST api/gratitude/{id}/react`.
- For text chat, create a conversation with `POST api/chat/conversations` and `{"username":"@calm_falcon_4821"}`. Connect Socket.IO with handshake auth `{ "token": accessToken }`; emit `chat:send` with `{"conversationId":"<uuid>","text":"You’ve got this!"}` and listen for `chat:message`. Handle `chat:error`, `chat:typing`, and `chat:read`. Respect block/DM-disabled responses and offer in-app block/report controls.
- Send backups only to the authenticated `api/backup/latest` endpoint. Keep schema version 1 and the Android `FocusBackupEngine` JSON keys; the server encrypts snapshots at rest, caps payloads at 5 MB, and strips safety-disable fields on read/write. Keep the client's 18+ protection enabled regardless of backup contents.
- Use `GET api/blocklist/latest` to verify the returned sorted `domains` array against its SHA-256 digest before applying additive rules. Admin publishing requires the `X-Admin-Key` header and should never be part of the Android app.
- Use `DELETE api/me` for account deletion. Handle `429` with backoff; handle `401` by rotating refresh credentials and retrying once.

## Safety and privacy notes

- Email/password hashes and refresh-token hashes are private; bearer tokens and request bodies are never written to structured request logs.
- Public endpoints return pseudonymous usernames, points, streak, badges and explicitly public Gratitude Wins only.
- Direct messages require recipient opt-in (`allowDms`); blocks apply in REST and Socket.IO paths. Unsafe links, explicit terms and abusive terms are rejected. Socket message sends are rate-limited per connection.
- Cloud backups are encrypted using AES-256-GCM and `BACKUP_ENCRYPTION_KEY`; losing this key makes existing backups unrecoverable. Store and rotate it using a managed secret store and re-encrypt snapshots as part of key rotation.
- `POST api/billing/webhook` and `POST api/admin/blocklist` require `X-Admin-Key`. Replace the webhook's shared-key placeholder with the payment provider's signature verification before production.
