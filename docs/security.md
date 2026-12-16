# Security

## Encryption
- `platform.app_config` is encrypted before it is saved, using `TokenCipher`.
- AES-256-GCM, which also detects an altered value. Each save uses a new random 12-byte IV; the column holds `base64(IV + encrypted data)`.
- The key is `APP_ENCRYPTION_KEY`: 32 bytes, base64 encoded (`openssl rand -base64 32`). It is never stored in the database, and the app does not start without it.
- If the key is lost or changed, saved values cannot be read; register the platforms again.
- Key rotation is not designed yet.

## API access
Every `/api/**` call needs `X-API-Key`, matching `APP_API_KEY`.
