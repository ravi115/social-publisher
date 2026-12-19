# Database

**Status: built.**

```mermaid
erDiagram
    platform ||--o{ account : "platform_id"
    platform ||--o{ oauth_state : "platform_id"
    account ||--o{ upload : "account_id"
    account ||--o{ upload_archive : "account_id"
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
| Instagram | `GET /me/assigned_instagram_accounts?fields=id,username,name,profile_picture_url` | `data[].id` |
| YouTube | `GET /youtube/v3/channels?part=snippet&mine=true` | `items[0].id` |
| LinkedIn | `GET /v2/userinfo` | `sub` |

One Instagram sign-in can cover several accounts: one row each. 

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

## Instagram operations
Tables for posting to Instagram ([API](api.md#instagram-operations), [LLD](lld.md#instagram-operations)).

**Rule for every table from here on:** `account_id` is part of the primary key and every query filters by it. Today one API key opens every account; when keys per account arrive, the check is added to the code and the tables do not change.

### upload
One row per upload request. It is the only record of what was asked and how far it got, so any replica, or the same one after a restart, can carry on.

**What this table is used for**
- Gives the caller an `upload_id` immediately, before anything is sent to Instagram.
- Keeps the request as it was sent, so a restarted server knows what to upload.
- Keeps Instagram's container ID the moment it exists, so a retry never creates or publishes twice.
- Holds when each upload is next due and which replica has it, so workers never take the same one.

| Column | Type | Null | Notes |
|---|---|---|---|
| `account_id` | uuid | no | Primary key, part 1. Foreign key to `account.id` |
| `id` | uuid | no | Primary key, part 2: the `upload_id` |
| `post_type` | varchar(16) | no | `REEL`, `IMAGE`, `STORY`, `CAROUSEL` |
| `request` | clob | no | The caller's JSON body, unchanged |
| `status` | varchar(16) | no | `ACCEPTED`, `PROCESSING`, `PUBLISHING`, `PUBLISHED`, `FAILED` |
| `container_id` | varchar(64) | yes | Instagram's container for this post (the one that gets published). Saved the moment Instagram returns it. For a carousel it is the whole-post container |
| `item_container_ids` | clob | yes | Carousel only: JSON list of the containers of the single pictures and videos, added and saved each time Instagram returns one. After a crash, only the missing items are created |
| `media_id` | varchar(64) | yes | Instagram's ID of the published post; what the publish call returns. Empty until published. Used to read the post later |
| `permalink` | varchar(2048) | yes | The public link to the post, for example `https://www.instagram.com/reel/...`. Read from Instagram with `media_id` right after publishing |
| `error` | varchar(2000) | yes | JSON, at most 2,000 characters: why it failed ([error rules](#error-rules)) |
| `attempts` | int | no | Failed tries of the current step; `0` otherwise |
| `next_run_at` | timestamp | no | When a worker should look at it next |
| `claimed_until` | timestamp | yes | A worker holds it until then; empty: free |
| `expires_at` | timestamp | no | `created_at` + 24 hours, when Instagram drops the container |
| `created_at`, `updated_at` | timestamp | no | |

Index: (`status`, `next_run_at`), used by the workers. No token is stored here; the account's token is read when a step runs. Instagram's access token never leaves `account`.

**Status**

| Status | Meaning | What was sent to Instagram |
|---|---|---|
| `ACCEPTED` | Saved; the container is being created | Nothing, or the create call (the answer may not be saved yet) |
| `PROCESSING` | Container saved; Instagram is processing the file | Create |
| `PUBLISHING` | Marked just before the publish call | Create; publish may or may not have gone out |
| `PUBLISHED` | Done; `media_id` and `permalink` set | Everything |
| `FAILED` | Stopped; `error` says why | Anything up to the failure |

### Error rules
`error` is small on purpose, whatever went wrong:
```json
{ "source": "PLATFORM", "status": 400, "detail": "Only photos or videos can be uploaded",
  "platform_error": { "message": "...", "type": "OAuthException", "code": 9004, "error_subcode": 2207052, "error_user_msg": "..." } }
```
| `source` | When | `detail` |
|---|---|---|
| `PLATFORM` | The platform refused | Its own user-facing message |
| `NETWORK` | Timeout, no answer, connection failed | One short sentence, for example `Instagram did not answer in time` |
| `SERVICE` | Our own failure | A short fixed sentence, for example `Internal error while posting`. **Never a stack trace or exception text**: that goes to the log only, as for every `500` |

- `detail` is cut to 500 characters, and each text in `platform_error` to 300, with `...` at the cut.
- `platform_error` keeps only `message`, `type`, `code`, `error_subcode`, `error_user_title`, `error_user_msg` and `fbtrace_id`. Nothing else the platform sends is stored, and a reply that is not JSON (for example an HTML error page) is not stored at all.
- The cut is made on the values, before the JSON is written, so it is always valid JSON of at most 2,000 characters. If it would still be longer, `platform_error` is reduced to `code` and `message`.

Disconnecting an account deletes its uploads and archived uploads. It is refused with `409` while one is `ACCEPTED`, `PROCESSING` or `PUBLISHING`.

### upload_archive
The cold store: finished uploads older than 30 days, kept for the dashboard and history. It keeps what is worth looking at later and drops what only the running upload needed.

| Column | Type | Null | Notes |
|---|---|---|---|
| `account_id` | uuid | no | Primary key, part 1. Foreign key to `account.id` |
| `id` | uuid | no | Primary key, part 2: the same `upload_id` as in `upload` |
| `post_type` | varchar(16) | no | |
| `status` | varchar(16) | no | `PUBLISHED` or `FAILED` |
| `media_id` | varchar(64) | yes | |
| `permalink` | varchar(2048) | yes | |
| `error` | varchar(2000) | yes | |
| `created_at` | timestamp | no | When the upload was accepted |
| `finished_at` | timestamp | no | The `updated_at` of the upload when it ended |
| `archived_at` | timestamp | no | When it was moved |

Not copied: `request` (it holds signed file URLs that have long expired), the container IDs, and the scheduling columns.

**Moving rows.** A scheduled job on every replica (`app.uploads.archive-cron`, default daily at 03:00) moves `PUBLISHED` and `FAILED` rows whose `updated_at` is older than `app.uploads.keep-days` (default 30). It works in batches of 500: copy the batch into `upload_archive`, delete it from `upload`, in one transaction. The primary key makes a copy that two replicas try at once harmless: one commits, the other rolls back and its rows are picked up on the next run. Unfinished uploads are never moved. The archive is not deleted from.

Reading an upload by ID looks in `upload`, then in `upload_archive`.

## Engine
H2 by default; PostgreSQL or MySQL through `DB_URL`. Tables are created and updated at startup by JPA/Hibernate; no Flyway. JSON is stored as text so all three behave the same. All tables use one connection pool ([architecture](architecture.md#pools-and-threads)).
