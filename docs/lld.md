# Low level design

**Status: for review, not built.**

## API key filter
`ApiKeyFilter` (`rest`) is a servlet filter that checks `X-API-Key` on every `/api/**` request. A missing or wrong key is answered by the filter itself with `401`, so no controller runs.

```mermaid
flowchart LR
  R[Request to /api/...] --> F{ApiKeyFilter:<br>key matches APP_API_KEY?}
  F -->|no| U[401, stops here]
  F -->|yes| C[Controller]
```

- The `401` body has the same format as other errors (`application/problem+json`): `{ "title": "Unauthorized", "status": 401, "detail": "Missing or wrong X-API-Key" }`.
- Keys are compared in constant time. The method and path of a rejected request are logged; the key is not.
- No key needed: `/callback/*`, the page, Swagger UI, the spec and the health check.
- The app will not start without `APP_API_KEY`.

## Platform registration

### From the spec to the code
1. `rest-base/src/main/resources/social-publisher.yaml` is written by hand. It is the contract.
2. At compile time [OpenAPI Generator](https://openapi-generator.tech/docs/generators/spring) (the maintained form of Swagger Codegen), Gradle plugin `org.openapi.generator` 7.28.0, generates from it into `rest-base/build/generated`.
3. `rest` implements the generated interface. Generated code is never edited or committed.

Generator settings: `spring`, `interfaceOnly`, `skipDefaultInterface`, `useSpringBoot4`, `useJackson3`, `useTags`, `openApiNullable=false`.

Generated: the interfaces `PlatformApi`, `LoginApi`, `AccountApi` (one per tag) and the models in the YAML.

### Classes
| Module | Class | Does |
|---|---|---|
| `rest` | `PlatformRegistrationController implements PlatformApi` | Converts between generated models and domain types; no logic |
| `api` | `PlatformService` | `register`, `list`, `listSupported`, `get`, `getByName`, `update`, `setStatus`, `delete` |
| `api` | `PlatformType` | `YOUTUBE`, `LINKEDIN`, `INSTAGRAM`; lookup ignores case |
| `api` | `PlatformRegistration`, `PlatformDescriptor`, `PostType`, `Operation` | Domain types |
| `impl` | `PlatformServiceImpl` | Rules: known name, required keys, one per platform, secret never returned |
| `impl` | `PlatformDefinition` | Interface, one per platform: `app_config` keys, post types, operations |
| `impl` | `YouTubeDefinition`, `LinkedInDefinition`, `InstagramDefinition` | The three definitions |
| `impl` | `PlatformEntity`, `PlatformJpaRepository`, `PlatformRepository` | Database layer for the [platform table](database.md) |
| `impl` | `TokenCipher` | Encrypts `app_config` on save, decrypts on read |

`PlatformRepository` is the only class that sees the encrypted text.

### Definition and `app_config`
A definition is code: it says what a platform needs and offers. `app_config` is data: your values for it, stored in the database.

| | Definition | `app_config` |
|---|---|---|
| Example for LinkedIn | keys `client_id`, `client_secret`, `scope`, `Linkedin-Version`, `X-Restli-Protocol-Version`; its post types and operations | `"client_id": "86ab..."`, `"Linkedin-Version": "202611"`, ... |
| Written by | The developer | The operator, when registering |
| Stored in | The code | `platform.app_config`, encrypted |
| Changes by | A new release | `PUT /api/platforms/{id}` |

Registration checks `app_config` against the definition's keys. The definition makes no calls to the platform; that is the job of the client (`LinkedInClient` and the others, below).

```mermaid
classDiagram
  PlatformApi <|.. PlatformRegistrationController
  PlatformRegistrationController --> PlatformService
  PlatformService <|.. PlatformServiceImpl
  PlatformServiceImpl --> PlatformRepository
  PlatformServiceImpl --> PlatformDefinition
  PlatformRepository --> PlatformJpaRepository
  PlatformRepository --> TokenCipher
  PlatformDefinition <|.. YouTubeDefinition
  PlatformDefinition <|.. LinkedInDefinition
  PlatformDefinition <|.. InstagramDefinition
```

### Register, step by step
```mermaid
sequenceDiagram
  participant C as Client
  participant R as PlatformRegistrationController
  participant S as PlatformServiceImpl
  participant D as PlatformRepository
  C->>R: POST /api/platforms
  R->>S: register(name, appConfig)
  S->>S: known name, required keys
  S->>D: save
  D->>D: encrypt app_config, insert
  D-->>S: registration
  S-->>R: registration without client_secret
  R-->>C: 201 with callback_url
```

### Errors
| Case | Status |
|---|---|
| Unknown name, missing key | `400` |
| Not found | `404` |
| Already registered (also enforced by the unique column) | `409` |
| Anything unexpected | `500` with the fixed message in [api](api.md); `ApiErrors` logs the stack trace |

`callback_url` is `OAUTH_REDIRECT_BASE` + `/callback/` + the name in lower case. The app will not start without an HTTPS `OAUTH_REDIRECT_BASE`.

Disabled platforms: `SignInServiceImpl` checks `enabled` before starting and completing a sign-in and throws `PlatformUnavailableException` (`api`), which becomes `503`. Publishing will use the same check.

Adding a platform: one new `PlatformType` value and one new `PlatformDefinition`; no table or API change.

## Sign-in and accounts

### Classes
| Module | Class | Does |
|---|---|---|
| `rest` | `LoginController implements LoginApi` | Starts sign-in, sets the cookie, handles the callback, redirects |
| `rest` | `AccountController implements AccountApi` | List, get, disconnect |
| `api` | `SignInService`, `AccountService` | Service interfaces |
| `api` | `PlatformClient` | `authorizationUrl`, `exchangeCode`, `accounts` |
| `impl` | `SignInServiceImpl`, `AccountServiceImpl` | The rules |
| `impl` | `PlatformClientFactory` | Creates a client on first use from `app_config`, keeps it, rebuilds it when `updated_at` changes |
| `impl` | `YouTubeClient`, `LinkedInClient`, `InstagramClient` | The calls to each platform |
| `impl` | `AccountEntity`, `AccountRepository`, `OAuthStateEntity`, `OAuthStateRepository` | Database layer; tokens encrypted here |
| root | `static/index.html` | The page: plain HTML and JavaScript, served by the app |

### Sign-in, step by step
```mermaid
sequenceDiagram
  participant B as Browser
  participant A as social-publisher
  participant P as Platform
  B->>A: POST connect (X-API-Key)
  A->>A: save state
  A-->>B: authorization_url and cookie
  B->>P: sign in and approve
  P-->>B: redirect to /callback with code and state
  B->>A: GET /callback
  A->>A: state is valid, unused and matches the cookie
  A->>P: exchange code for token
  A->>P: who is this account, what was granted
  A->>A: save account, tokens encrypted
  A-->>B: redirect to the page
```

### Calls per platform
| Platform | Token | Account and permissions | Permissions required |
|---|---|---|---|
| Instagram | `oauth/access_token` | `debug_token`, `me/assigned_instagram_accounts` | `instagram_basic`, `instagram_content_publish` |
| YouTube | `token` | `channels?mine=true`; `scope` in the token response | `youtube.force-ssl` |
| LinkedIn | `accessToken` | `v2/userinfo`; `scope` in the token response | `openid`, `profile`, `w_member_social` |

Payloads: [knowledgebase](../knowledgebase/curl/). Renewing tokens is part of publishing, which uses them.
