# Database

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

### Instagram (unified login)
| Key | Where you get it | Used as |
|---|---|---|
| `client_id` | Meta App ID (App settings > Basic) | Sign-in and token requests |
| `client_secret` | Meta App Secret (same page) | Token requests |
| `config_id` | The login configuration's ID (Facebook Login for Business > Configurations) | Sign-in request |
| `api_version` | We choose it | Version part of the URL |

```json
{ "client_id": "...", "client_secret": "...", "config_id": "...", "api_version": "v27.0" }
```

There is no `scope`: the permissions are chosen inside the login configuration. It must hold only `instagram_basic` and `instagram_content_publish`.

**Not in this table:** platform addresses (in the code of that platform), the callback URL (derived, see [docker](docker.md)), the sign-in code (used once, never stored).

## Engine
H2 by default; PostgreSQL or MySQL through `DB_URL`. Tables are created and updated at startup by JPA/Hibernate; no Flyway. JSON is stored as text so all three behave the same.
