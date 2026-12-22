# API keys

## Our keys (now)

The server needs two secrets. Both are random bytes made with `openssl`, which reads the operating system's secure random source.

1. On the server, make the encryption key: `openssl rand -base64 32` (exactly 32 bytes; see [security](security.md)).
2. On the server, make the API key: `openssl rand -hex 32` (64 characters; clients send it as `X-API-Key`).
3. Put both in the server's env file as `APP_ENCRYPTION_KEY` and `APP_API_KEY`, and set the file's permissions to `600` (`chmod 600`).
4. Save a copy of both in your password manager; never in git, chat or an online generator.
5. Start the container with that env file ([docker](docker.md)).

- **Lost encryption key:** the stored platform tokens cannot be read; reconnect every account.
- **New encryption key:** has the same effect, so change it only when it leaked.
- **New API key:** change `APP_API_KEY` and restart; only the clients need the new value.

## Keys per user (next stage, not built)

Today one shared `APP_API_KEY` serves the owner. Per-user keys come after testing, before anyone else uses the service.

1. A person enters an email; we send a one-time link to that address to prove it is theirs.
2. After the link is opened, we make a random key (`openssl rand -hex 32` equivalent) and show it once.
3. We store only its SHA-256 hash with the email; the key itself is never stored.
4. Every call is matched by the hash of its `X-API-Key`; the user behind it owns the accounts and uploads.
5. A lost key is replaced through a new email link, which makes the old key stop working.
6. The shared `APP_API_KEY` stays as the owner's admin key.

Open for later: a free mail sender for the link, a limit on requests per key, and a table for users and their key hashes ([database](database.md)).
