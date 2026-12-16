# Security

## Encryption
- `platform.app_config`, `account.access_token` and `account.refresh_token` are encrypted before they are saved, using `TokenCipher`.
- AES-256-GCM, which also detects an altered value. Each save uses a new random 12-byte IV; the column holds `base64(IV + encrypted data)`.
- The key is `APP_ENCRYPTION_KEY`: 32 bytes, base64 encoded (`openssl rand -base64 32`). It is never stored in the database, and the app does not start without it.
- If the key is lost or changed, saved values cannot be read; register the platforms and connect the accounts again.
- Key rotation is not designed yet.

## Who can do what
There is one operator, who holds `APP_API_KEY`. Every `/api/**` call needs it in `X-API-Key`, so only the operator can register platforms, start a sign-in, or see and remove accounts.

Open without the key: the UI itself (no data until a key is entered), Swagger UI and the spec, `/callback/**` and the health check.

## Sign-in protection
- `state` is random, works once, expires after 10 minutes and must match a cookie set in the same browser. A link sent by someone else cannot attach their sign-in.
- The callback is HTTPS only. Codes and tokens are never logged.
- A sign-in that lacks a needed permission is rejected and nothing is saved.

## The page
The API key is kept in the browser tab only (`sessionStorage`) and is never put in a URL.

The UI and API share one address. The UI sends a content security policy and no referrer. Both ports are published to `127.0.0.1` unless you choose to expose them.
