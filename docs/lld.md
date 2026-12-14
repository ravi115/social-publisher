# Low level design

## Classes
```mermaid
classDiagram
  class PlatformAdapter {
    <<interface>>
    +authorizationUrl(state, redirectUri)
    +exchangeCode(code, redirectUri)
    +refresh(tokens)
    +refreshWindow()
    +requiresMediaUrl()
    +profile(tokens)
    +validate(command)
    +publish(tokens, account, command)
  }
  PlatformAdapter <|.. YouTubeAdapter
  PlatformAdapter <|.. LinkedInAdapter
  PlatformAdapter <|.. InstagramAdapter
  AccountOperations <|.. AccountService
  PublishOperations <|.. PublishService
  AccountService --> PlatformAdapter
  PublishService --> PlatformAdapter
  AccountService --> AccountRepository
  PublishService --> PostRepository
  PublishService --> MediaStorage
  PublishService --> MediaDownloader
  AccountRepository --> TokenCipher
```

## Login
```mermaid
sequenceDiagram
  participant B as Browser
  participant A as App
  participant DB as Database
  participant P as Platform
  B->>A: GET /connect/youtube
  A->>DB: save state (10 minutes, single use)
  A-->>B: redirect to platform
  B->>P: sign in and consent
  P-->>B: redirect to /callback/youtube
  B->>A: code and state
  A->>DB: consume state
  A->>P: exchange code, read profile
  A->>DB: save encrypted tokens
```

## Publish
`POST /api/posts` validates, stores the post as `PUBLISHING`, answers 202 and publishes in the background. It ends as `PUBLISHED` or `FAILED`; a post interrupted by a restart becomes `UNKNOWN`. Publishing is never retried, and an `Idempotency-Key` stops double posts.

## Tokens
Encrypted with AES-256-GCM. Renewed before publishing, and by a daily job, once inside the window each adapter declares.

## Errors
400 bad input or platform not configured, 401 missing API key, 404 unknown id, 409 reconnect needed, 502 platform rejected a call.
