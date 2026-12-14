# Low level design

## Classes
```mermaid
classDiagram
  class PlatformAdapter {
    <<interface>>
    +authorizationUrl(state, redirectUri)
    +exchangeCode(code, redirectUri)
    +refresh(tokens)
    +profile(tokens)
    +validate(command)
    +publish(tokens, account, command)
  }
  PlatformAdapter <|.. YouTubeAdapter
  PlatformAdapter <|.. LinkedInAdapter
  PlatformAdapter <|.. InstagramAdapter
  AccountService --> PlatformAdapter
  PublishService --> PlatformAdapter
  AccountService --> AccountRepository
  PublishService --> PostRepository
  PublishService --> MediaStorage
  AccountRepository --> TokenCipher
```

## Login
```mermaid
sequenceDiagram
  participant B as Browser
  participant A as App
  participant DB as Postgres
  participant P as Platform
  B->>A: GET /connect/youtube
  A->>DB: save state (10 min, single use)
  A-->>B: 302 to platform
  B->>P: sign in and consent
  P-->>B: 302 /callback/youtube?code&state
  B->>A: callback
  A->>DB: delete state (must exist)
  A->>P: exchange code, read profile
  A->>DB: save encrypted tokens
```

## Publish
```mermaid
sequenceDiagram
  participant C as Client
  participant A as App
  participant DB as Postgres
  participant P as Platform
  C->>A: POST /api/posts (Idempotency-Key)
  A->>A: validate
  A->>DB: insert PUBLISHING
  A-->>C: 202 post id
  A->>P: upload and publish (background)
  A->>DB: PUBLISHED or FAILED
```

## Data model
```mermaid
erDiagram
  account ||--o{ post : has
  account { uuid id PK
    text platform
    text external_id
    text access_token_enc
    text refresh_token_enc
    timestamptz expires_at }
  post { uuid id PK
    uuid account_id FK
    text idempotency_key UK
    text status
    text external_id
    text error }
  oauth_state { text state PK
    text platform
    timestamptz expires_at }
```

## Post states
`PUBLISHING` → `PUBLISHED` | `FAILED` | `UNKNOWN` (app stopped mid-publish).

## Errors
| Cause | HTTP |
|-------|------|
| Bad input or platform not configured | 400 |
| Missing API key | 401 |
| Unknown id | 404 |
| Reconnect needed | 409 |
| Platform rejected a login call | 502 |

## Token refresh
Before publishing: 5 minutes ahead of expiry, 7 days for Instagram. A pasted token has no known expiry and is not refreshed.
