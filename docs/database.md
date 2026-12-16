# Database

Requirement: built-in H2, portable to other relational databases, schema created and updated at startup.

JPA/Hibernate with `ddl-auto=update`; no Flyway and no SQL scripts.

| Database | How | Tested |
|----------|-----|--------|
| H2 (default) | File in `/data` | Yes |
| PostgreSQL | `DB_URL=jdbc:postgresql://host:5432/publisher` | Yes |
| MySQL | `DB_URL=jdbc:mysql://host:3306/publisher` | Yes (8.4) |

Other databases need their JDBC driver added and are untested. The database and user must exist; tables are created at startup.

## Proposed design: platform registration

**Status: for review. Not built.** The current tables are under [Schema](#schema).

```mermaid
erDiagram
    platform ||--o{ account : "platform_id"
    platform ||--o{ oauth_state : "platform_id"
    account ||--o{ post : "account_id"
```

### platform (new)
One registered developer app per platform.

| Column | Type | Null | Notes |
|---|---|---|---|
| `id` | uuid | no | Primary key: the platform ID |
| `platform` | varchar(32) | no | Unique. `YOUTUBE`, `LINKEDIN`, `INSTAGRAM`, later others |
| `app_config` | clob | no | JSON with that platform's settings, encrypted as a whole |
| `created_at` | timestamp | no | |
| `updated_at` | timestamp | no | |

`app_config` before encryption:
```json
{ "clientId": "...", "clientSecret": "...", "scopes": ["https://www.googleapis.com/auth/youtube.force-ssl"] }
```
```json
{ "clientId": "...", "clientSecret": "...", "apiVersion": "202611", "restliProtocolVersion": "2.0.0", "scopes": ["openid", "profile", "w_member_social"] }
```
```json
{ "clientId": "...", "clientSecret": "...", "apiVersion": "v27.0", "scopes": ["instagram_business_basic", "instagram_business_content_publish"] }
```
For LinkedIn, `apiVersion` is sent as the `Linkedin-Version` header and `restliProtocolVersion` as `X-Restli-Protocol-Version`.

What it takes to get an access token, and where each value lives:

| Value | Belongs to | Where |
|---|---|---|
| Client ID, client secret | The developer app | `platform.app_config` |
| Code | One user's sign-in | Arrives at the callback, exchanged at once, **not stored** |
| Callback URL | The installation | `OAUTH_REDIRECT_BASE` + `/callback/{platform}` |
| Access and refresh tokens | One connected account | `account` table, encrypted |

A new setting is a new JSON field, not a new column. It is stored as text, not a database JSON type, so H2, PostgreSQL and MySQL behave the same.

### account (changed)
`platform` is replaced by `platform_id` (foreign key to `platform.id`). Unique: (`platform_id`, `external_id`). Other columns stay.

### post (changed)
| Column | Type | Null | Notes |
|---|---|---|---|
| `id` | uuid | no | Primary key |
| `account_id` | uuid | no | **Foreign key** to `account.id` |
| `post_type` | varchar(32) | no | `TEXT`, `IMAGE`, `MULTI_IMAGE`, `VIDEO`, `REEL`, `CAROUSEL`, `STORY` |
| `content` | clob | no | JSON input for this post; replaces `title` and `caption` |
| `status` | varchar(32) | no | Current values plus `DELETED` |
| `idempotency_key` | varchar(255) | yes | Unique |
| `external_id` | varchar(255) | yes | Platform's post ID, used for get and delete |
| `permalink` | varchar(2048) | yes | Link to the post, where the platform gives one |
| `error` | clob | yes | |
| `created_at`, `updated_at` | timestamp | no | |

`content` examples (YouTube video, LinkedIn text, Instagram reel):
```json
{ "title": "My video", "description": "About it", "privacy": "private", "madeForKids": false,
  "mediaUrl": "https://...", "coverUrl": "https://..." }
```
```json
{ "text": "My post", "visibility": "PUBLIC" }
```
```json
{ "caption": "My reel", "mediaUrl": "https://...", "coverUrl": "https://...", "shareToFeed": true }
```

### oauth_state (changed)
`platform` is replaced by `platform_id` (foreign key).

Changing these tables is not add-only. That is acceptable only because nothing has been released.

### Registration API
| Method | Path | Does |
|---|---|---|
| POST | `/api/platforms` | Register: `{ "platform": "LINKEDIN", "config": { ... } }` |
| GET | `/api/platforms` | List; secrets are never returned |
| PUT | `/api/platforms/{id}` | Replace the config |
| DELETE | `/api/platforms/{id}` | Refused while accounts exist |

All need the `X-API-Key` header. The config is checked against that platform's fields before it is saved.

### Code design
```text
PlatformFactory.get(platformId)
  -> returns the cached PlatformClient for that id
  -> first time: read the row, decrypt app_config, load it with the platform's config loader, create the client
  -> if updated_at has changed: build it again

PlatformModule (one per platform: YouTube, LinkedIn, Instagram)
  configLoader   JSON -> typed config, rejects missing fields
  postTypes      which post types it supports
  validate       checks the content for a post type
  publish, get, delete
```
A new platform is one new module and a registration call, with no schema change. An unsupported operation (LinkedIn get, Instagram delete) returns a clear "not supported" answer.

### To decide
1. **Environment variables:** remove `*_CLIENT_ID` and `*_CLIENT_SECRET` so the registration API is the only way (recommended), or keep them to fill the table on first start?
2. **One app per platform:** the unique `platform` column allows one. Is that enough?

## Schema

Taken from the statements Hibernate runs on H2 at first start. PostgreSQL and MySQL use their own type names for the same columns (`uuid`, `clob`, `timestamp`).

```mermaid
erDiagram
    account ||..o{ post : "account_id (no foreign key)"
    account {
        uuid id PK
        varchar platform
        varchar external_id
    }
    post {
        uuid id PK
        uuid account_id "not enforced"
        varchar idempotency_key UK
    }
    oauth_state {
        varchar state PK
    }
```

### account
One connected platform account.

| Column | Type | Null | Notes |
|--------|------|------|-------|
| `id` | uuid | no | Primary key |
| `platform` | varchar(32) | no | `YOUTUBE`, `LINKEDIN`, `INSTAGRAM` |
| `external_id` | varchar(255) | no | The platform's id for the account |
| `display_name` | varchar(255) | no | |
| `access_token_enc` | clob | no | Encrypted (AES-256-GCM) |
| `refresh_token_enc` | clob | yes | Encrypted |
| `expires_at` | timestamp with time zone | yes | Access token expiry |
| `updated_at` | timestamp with time zone | no | |

Unique: (`platform`, `external_id`), so reconnecting an account updates its row.

### post
One publish request and its result.

| Column | Type | Null | Notes |
|--------|------|------|-------|
| `id` | uuid | no | Primary key |
| `account_id` | uuid | no | Holds `account.id`; no foreign key |
| `idempotency_key` | varchar(255) | yes | Unique |
| `status` | varchar(32) | no | `PUBLISHING`, `PUBLISHED`, `FAILED`, `UNKNOWN` |
| `title` | clob | yes | |
| `caption` | clob | yes | |
| `external_id` | varchar(255) | yes | The platform's id for the published post |
| `error` | clob | yes | Failure reason |
| `created_at` | timestamp with time zone | no | |
| `updated_at` | timestamp with time zone | no | |

### oauth_state
One-time value that ties a platform's login callback to a login this app started. Related to no other table.

| Column | Type | Null | Notes |
|--------|------|------|-------|
| `state` | varchar(64) | no | Primary key |
| `platform` | varchar(32) | no | |
| `expires_at` | timestamp with time zone | no | 10 minutes after login starts |

## Keys, joins and indexes
- Primary keys: one per table, as above.
- Foreign keys: **none**. The entities hold `account_id` as a plain value, not a JPA relationship.
- Joins: **none**. Every query reads or changes a single table.
- Deleting an account: the app deletes its posts, then the account, as two separate steps. The database does not guard this, so a failure between them, or a publish request arriving at the same moment, can leave the two tables inconsistent.
- Indexes: only those behind the primary keys and the two unique constraints.

## Rules for changes
- Add only: new columns are nullable or have a default. `update` does not rename, drop or move data.
- Store enums as strings in entities, so a new platform needs no schema change.
- No database-specific column types or native queries.
- If data ever has to be moved, introduce Flyway then, starting from a baseline.
