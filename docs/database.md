# Database

**Status: built.**

```mermaid
erDiagram
    platform ||--o{ account : "platform_id"
    platform ||--o{ oauth_state : "platform_id"
```

## platform
Where a platform is registered. One row per platform.

**What this table is used for**
- Records which platforms this installation can use.
- Holds each platform's developer app details, so nothing about a platform is fixed in configuration files.
- Gives each registration its own ID, which other tables will refer to.
- Lets a new platform be added without changing the table.

| Column | Type | Null | Notes |
|---|---|---|---|
| `id` | uuid | no | Primary key: the platform ID |
| `platform` | varchar(32) | no | Unique. `YOUTUBE`, `LINKEDIN`, `INSTAGRAM`, later others |
| `app_config` | clob | no | JSON, encrypted as a whole ([security](security.md)) |
| `enabled` | boolean | no | `true` on registration; `false` while temporarily switched off |
| `status_message` | varchar(255) | yes | Shown while disabled; cleared on enable |
| `created_at` | timestamp | no | |
| `updated_at` | timestamp | no | |

## app_config
**What it does**
- Holds what is needed to initialize the client for a platform.
- Supplies the values for that platform's sign-in requests and request headers.

**Rule:** each key is exactly the name the platform uses for that value, whether a request field or a header. Only a value that has no such name (Instagram's version, which is part of the URL) gets our own key.

### YouTube
| Key | Used as |
|---|---|
| `client_id` | Sign-in and token requests |
| `client_secret` | Token requests |
| `scope` | Sign-in request |

```json
{ "client_id": "...", "client_secret": "...", "scope": "https://www.googleapis.com/auth/youtube.force-ssl" }
```

### LinkedIn
| Key | Used as |
|---|---|
| `client_id` | Sign-in and token requests |
| `client_secret` | Token requests |
| `scope` | Sign-in request |
| `Linkedin-Version` | Header on every `/rest` call |
| `X-Restli-Protocol-Version` | Header on every `/rest` call |

```json
{ "client_id": "...", "client_secret": "...", "scope": "openid profile w_member_social",
  "Linkedin-Version": "202611", "X-Restli-Protocol-Version": "2.0.0" }
```

### Instagram (Facebook Login for Business, user access token)
| Key | Where you get it | Used as |
|---|---|---|
| `client_id` | Meta App ID (App settings > Basic) | Sign-in and token requests |
| `client_secret` | Meta App Secret (same page) | Token requests |
| `config_id` | The ID of a login configuration of type **User access token** (Facebook Login for Business > Configurations) | Sign-in request |
| `api_version` | We choose it | Version part of the URL |

```json
{ "client_id": "...", "client_secret": "...", "config_id": "...", "api_version": "v27.0" }
```

There is no `scope`: the permissions are chosen inside the login configuration. It must hold only `instagram_basic`, `instagram_content_publish`, `pages_show_list` and `pages_read_engagement`. The token lasts about 60 days (`expires_at`).

**Not in this table:** platform addresses (in the code of that platform), the callback URL (derived, see [docker](docker.md)), the sign-in code (used once, never stored).

## account
One connected account on a platform.

**What this table is used for**
- Keeps each account's tokens, so the app can publish for it later.
- Gives each account our own ID, used in our API.
- Shows who is connected and whether they need to sign in again.

| Column | Type | Null | From | Notes |
|---|---|---|---|---|
| `id` | uuid | no | We generate it | Primary key |
| `platform_id` | uuid | no | The registration | Foreign key to `platform.id` |
| `external_id` | varchar(255) | no | The platform | See below |
| `username` | varchar(255) | yes | The platform | Empty for LinkedIn |
| `display_name` | varchar(255) | no | The platform | |
| `picture_url` | varchar(2048) | yes | The platform | Can expire |
| `access_token` | clob | no | Sign-in | Encrypted |
| `refresh_token` | clob | yes | Sign-in | Encrypted; YouTube |
| `scopes` | varchar(1000) | no | The platform | What the user actually granted |
| `token_issued_at` | timestamp | no | We record it | When the token arrived |
| `expires_at` | timestamp | yes | `token_issued_at` + `expires_in` | Empty: does not expire |
| `created_at`, `updated_at` | timestamp | no | We record them | |

Unique: (`platform_id`, `external_id`). Signing in again updates the same row.

**Where `external_id` comes from** (a second call, made with the new token):

| Platform | Call | Field |
|---|---|---|
| Instagram | `GET /me/accounts?fields=instagram_business_account{...}` | `data[].instagram_business_account.id` |
| YouTube | `GET /youtube/v3/channels?part=snippet&mine=true` | `items[0].id` |
| LinkedIn | `GET /v2/userinfo` | `sub` |

One Instagram sign-in can cover several accounts: one row each. A Page with no Instagram account is skipped.

## oauth_state
Remembers which sign-ins this app started.

1. **Connect** creates a random `state`, saves it here and puts it in the platform's login URL.
2. The platform sends the same `state` back to `/callback/{platform}`.
3. The callback cannot require the API key, so it accepts the sign-in only if the `state` is in this table and matches the browser's cookie.

This stops someone else from attaching an account through a link they made. A row is deleted when used and ignored after 10 minutes.

| Column | Type | Null | Notes |
|---|---|---|---|
| `state` | varchar(64) | no | Primary key; random, sent to the platform and returned to us |
| `platform_id` | uuid | no | Foreign key to `platform.id` |
| `expires_at` | timestamp | no | |

A platform registration cannot be deleted while it has accounts.

## Engine
H2 by default; PostgreSQL or MySQL through `DB_URL`. Tables are created and updated at startup by JPA/Hibernate; no Flyway. JSON is stored as text so all three behave the same.
