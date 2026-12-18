# Low level design

**Status: built.**

In the class diagrams `-` is private, `+` is public, `#` is protected, `$` is static and `Map` is String to String.

## Auth filter
`AuthFilter` is a servlet filter in `rest`. It runs before every `/api/**` request and answers `401` itself, so no controller runs for an unauthorized request. How a request is checked sits behind `RequestAuthenticator`: today `ApiKeyAuthenticator` (`X-API-Key`). Another method replaces that one class, not the filter or the controllers.

```mermaid
classDiagram
  class AuthFilter {
    -RequestAuthenticator authenticator
    -ObjectMapper json
    #shouldNotFilter(HttpServletRequest request) boolean
    #doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain) void
    -reject(HttpServletResponse response) void
  }
  class RequestAuthenticator {
    <<interface>>
    +authenticate(HttpServletRequest request) boolean
  }
  class ApiKeyAuthenticator {
    -byte[] expectedKey
    +authenticate(HttpServletRequest request) boolean
  }
  AuthFilter --> RequestAuthenticator
  RequestAuthenticator <|.. ApiKeyAuthenticator
```

```mermaid
sequenceDiagram
  participant C as Client
  participant F as AuthFilter
  participant A as ApiKeyAuthenticator
  participant R as Controller
  C->>F: request to /api/...
  F->>A: authenticate(request)
  alt not authorized
    A-->>F: false
    F-->>C: 401 problem+json
  else authorized
    A-->>F: true
    F->>R: chain.doFilter(request, response)
    R-->>C: response
  end
```

- `401` body: `{ "title": "Unauthorized", "status": 401, "detail": "Missing or wrong X-API-Key" }`.
- Keys are compared in constant time. The method and path of a rejected request are logged; the key is not.
- Not filtered: `/callback/*`, the page, Swagger UI, the spec and the health check.
- The app will not start without `APP_API_KEY`.

## Platform registration

### From the spec to the code
1. `rest-base/src/main/resources/social-publisher.yaml` is written by hand. It is the contract.
2. At compile time [OpenAPI Generator](https://openapi-generator.tech/docs/generators/spring) (the maintained form of Swagger Codegen), Gradle plugin `org.openapi.generator` 7.28.0, generates from it into `rest-base/build/generated`.
3. `rest` implements the generated interface. Generated code is never edited or committed.

Generator settings: `spring`, `interfaceOnly`, `skipDefaultInterface`, `useSpringBoot4`, `useJackson3`, `useTags`, `openApiNullable=false`, `useEnumCaseInsensitive`.

**Platform type check:** `platform` is the `Platform` enum in the spec, so an unknown name (such as `SPOTIFY`) is rejected while the request is read, before the service. No separate validator. `RestConfig` applies the same any-case rule to paths and queries, and `ApiErrors` turns the rejection into `400 Invalid platform type. Supported: ...`.

Generated: the interfaces `PlatformApi`, `LoginApi`, `AccountApi` (one per tag) and the models in the YAML.

### Controller and service
`rest` converts between generated models and domain types, with no logic. `api` holds the interface and types, `impl` the rules.

```mermaid
classDiagram
  class PlatformRegistrationController {
    -PlatformService platformService
    +registerPlatform(PlatformRegistrationRequest request) ResponseEntity
    +listPlatforms() ResponseEntity
    +listSupportedPlatforms() ResponseEntity
    +getPlatform(Platform platform) ResponseEntity
    +updatePlatform(Platform platform, PlatformUpdateRequest request) ResponseEntity
    +setPlatformStatus(Platform platform, PlatformStatusRequest request) ResponseEntity
    +deletePlatform(Platform platform) ResponseEntity
  }
  class PlatformService {
    <<interface>>
    +register(String platform, Map appConfig) PlatformRegistration
    +list() List~PlatformRegistration~
    +listSupported() List~PlatformDescriptor~
    +get(String platform) PlatformRegistration
    +update(String platform, Map appConfig) PlatformRegistration
    +setStatus(String platform, boolean enabled, String message) PlatformRegistration
    +delete(String platform) void
  }
  class PlatformServiceImpl {
    -PlatformRepository platforms
    -AccountRepository accounts
    -List~PlatformDefinition~ definitions
    -String redirectBase
    -requireKeys(PlatformDefinition definition, Map appConfig) void
  }
  class PlatformRegistration {
    UUID id
    PlatformType platform
    Map appConfig
    boolean enabled
    String statusMessage
    String callbackUrl
    Instant createdAt
    Instant updatedAt
  }
  class PlatformDescriptor {
    PlatformType platform
    boolean registered
    Boolean enabled
    String message
    List~String~ appConfigKeys
    List~PostType~ postTypes
    List~Operation~ operations
  }
  class PlatformType {
    <<enumeration>>
    YOUTUBE
    LINKEDIN
    INSTAGRAM
    +from(String name)$ PlatformType
  }
  PlatformRegistrationController --> PlatformService
  PlatformService <|.. PlatformServiceImpl
  PlatformService ..> PlatformRegistration
  PlatformService ..> PlatformDescriptor
  PlatformRegistration --> PlatformType
```

### Definitions
A definition is code: it says what a platform needs and offers. `app_config` is data: your values for it, stored in the database.

```mermaid
classDiagram
  class PlatformDefinition {
    <<interface>>
    +platform() PlatformType
    +appConfigKeys() List~String~
    +postTypes() List~PostType~
    +operations() List~Operation~
  }
  class YouTubeDefinition {
    +platform() PlatformType
    +appConfigKeys() List~String~
    +postTypes() List~PostType~
    +operations() List~Operation~
  }
  class LinkedInDefinition {
    +platform() PlatformType
    +appConfigKeys() List~String~
    +postTypes() List~PostType~
    +operations() List~Operation~
  }
  class InstagramDefinition {
    +platform() PlatformType
    +appConfigKeys() List~String~
    +postTypes() List~PostType~
    +operations() List~Operation~
  }
  class PostType {
    <<enumeration>>
    TEXT
    IMAGE
    CAROUSEL
    VIDEO
    REEL
    STORY
  }
  class Operation {
    <<enumeration>>
    PUBLISH
    GET
    DELETE
  }
  PlatformDefinition <|.. YouTubeDefinition
  PlatformDefinition <|.. LinkedInDefinition
  PlatformDefinition <|.. InstagramDefinition
  PlatformDefinition ..> PostType
  PlatformDefinition ..> Operation
```

What each one returns:

| Method | `YouTubeDefinition` | `LinkedInDefinition` | `InstagramDefinition` |
|---|---|---|---|
| `platform()` | `YOUTUBE` | `LINKEDIN` | `INSTAGRAM` |
| `appConfigKeys()` | `client_id`, `client_secret`, `scope` | `client_id`, `client_secret`, `scope`, `Linkedin-Version`, `X-Restli-Protocol-Version` | `client_id`, `client_secret`, `config_id`, `api_version` |
| `postTypes()` | `VIDEO` | `TEXT`, `IMAGE`, `CAROUSEL`, `VIDEO` | `IMAGE`, `REEL`, `CAROUSEL`, `STORY` |
| `operations()` | `PUBLISH`, `GET`, `DELETE` | `PUBLISH`, `DELETE` | `PUBLISH`, `GET` |

### Database layer
Stores the [platform table](database.md). `PlatformRepository` is the only class that sees the encrypted text.

```mermaid
classDiagram
  class PlatformRepository {
    -PlatformJpaRepository jpa
    -TokenCipher cipher
    -ObjectMapper json
    +save(PlatformRegistration registration) PlatformRegistration
    +findById(UUID id) Optional~PlatformRegistration~
    +findByPlatform(PlatformType platform) Optional~PlatformRegistration~
    +findAll() List~PlatformRegistration~
    +deleteById(UUID id) void
  }
  class PlatformJpaRepository {
    <<interface>>
    +findByPlatform(PlatformType platform) Optional~PlatformEntity~
  }
  class PlatformEntity {
    -UUID id
    -PlatformType platform
    -String appConfig
    -boolean enabled
    -String statusMessage
    -Instant createdAt
    -Instant updatedAt
  }
  class TokenCipher {
    -SecretKeySpec key
    -SecureRandom random
    +encrypt(String plain) String
    +decrypt(String encoded) String
  }
  PlatformRepository --> PlatformJpaRepository
  PlatformRepository --> TokenCipher
  PlatformJpaRepository --> PlatformEntity
```

### Register, step by step
```mermaid
sequenceDiagram
  participant C as Client
  participant F as AuthFilter
  participant R as PlatformRegistrationController
  participant S as PlatformServiceImpl
  participant D as PlatformRepository
  C->>F: POST /api/platforms
  F->>F: authenticate, 401 stops here
  F->>R: registerPlatform(request)
  R->>S: register(platform, appConfig)
  S->>S: PlatformType.from(platform), requireKeys
  S->>D: save(registration)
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
| Platform disabled | `503` (`PlatformUnavailableException`) |
| Anything unexpected | `500` with the fixed message in [api](api.md); `ApiErrors` logs the stack trace |

`callback_url` is `OAUTH_REDIRECT_BASE` + `/callback/` + the name in lower case. The app will not start without an HTTPS `OAUTH_REDIRECT_BASE`.

Adding a platform: one new `PlatformType` value, one `PlatformDefinition` and one `PlatformClient`; no table or API change.

## Sign-in and accounts

### Controllers and services
```mermaid
classDiagram
  class LoginController {
    -SignInService signInService
    +startSignIn(String platform) ResponseEntity
    +completeSignIn(String platform, String code, String state, String error, String oauthState) ResponseEntity
  }
  class AccountController {
    -AccountService accountService
    +listAccounts(String platform) ResponseEntity
    +getAccount(UUID id) ResponseEntity
    +disconnectAccount(UUID id) ResponseEntity
  }
  class SignInService {
    <<interface>>
    +start(PlatformType platform) SignInStart
    +complete(PlatformType platform, String code, String state, String error, String cookieState) SignInResult
  }
  class SignInServiceImpl {
    -PlatformRepository platforms
    -OAuthStateRepository states
    -AccountRepository accounts
    -PlatformClientFactory clients
    -String redirectBase
  }
  class AccountService {
    <<interface>>
    +list(PlatformType platform) List~Account~
    +get(UUID id) Account
    +disconnect(UUID id) void
  }
  class AccountServiceImpl {
    -AccountRepository accounts
  }
  class SignInStart {
    String authorizationUrl
    String state
  }
  class SignInResult {
    <<enumeration>>
    CONNECTED
    CANCELLED
    EXPIRED
    PERMISSIONS
    PLATFORM
    UNAVAILABLE
  }
  LoginController --> SignInService
  AccountController --> AccountService
  SignInService <|.. SignInServiceImpl
  AccountService <|.. AccountServiceImpl
  SignInService ..> SignInStart
  SignInService ..> SignInResult
```

### Platform clients
A client makes the calls to one platform, using that platform's `app_config`.

```mermaid
classDiagram
  class PlatformClientFactory {
    -Map cache
    +clientFor(PlatformRegistration registration) PlatformClient
  }
  class PlatformClient {
    <<interface>>
    +requiredPermissions() List~String~
    +authorizationUrl(String state, String redirectUri) String
    +exchangeCode(String code, String redirectUri) TokenSet
    +accounts(TokenSet tokens) List~PlatformAccount~
  }
  class AbstractPlatformClient {
    <<abstract>>
    #Map appConfig
    #PlatformUrls urls
    #RestClient http
    #get(URI uri, String bearer) JsonNode
    #postForm(URI uri, Map fields) JsonNode
  }
  class YouTubeClient
  class LinkedInClient
  class InstagramClient
  class PlatformUrls {
    URI authorizeUrl
    URI tokenUrl
    URI apiUrl
  }
  class TokenSet {
    String accessToken
    String refreshToken
    Instant issuedAt
    Instant expiresAt
  }
  class PlatformAccount {
    String externalId
    String username
    String displayName
    String pictureUrl
    List~String~ scopes
  }
  PlatformClientFactory ..> PlatformClient
  PlatformClient <|.. AbstractPlatformClient
  AbstractPlatformClient <|-- YouTubeClient
  AbstractPlatformClient <|-- LinkedInClient
  AbstractPlatformClient <|-- InstagramClient
  PlatformClient ..> TokenSet
  PlatformClient ..> PlatformAccount
```

Each client implements all four `PlatformClient` methods. The factory creates a client on first use, keeps it in `cache` (platform ID to client) and rebuilds it when `updated_at` changes.

Each platform's three URLs come from configuration (`app.platforms.<name>.authorize-url`, `token-url`, `api-url`) and default to the platform's real addresses. [API tests](test.md) point them at a mock, so the tested code is the shipped code.

### Database layer
Stores the [account and oauth_state tables](database.md). Tokens are encrypted in `AccountRepository`.

```mermaid
classDiagram
  class AccountRepository {
    -AccountJpaRepository jpa
    -TokenCipher cipher
    +save(UUID platformId, PlatformAccount account, TokenSet tokens) Account
    +findAll(PlatformType platform) List~Account~
    +findById(UUID id) Optional~Account~
    +existsByPlatformId(UUID platformId) boolean
    +deleteById(UUID id) void
  }
  class AccountJpaRepository {
    <<interface>>
    +findByPlatformIdAndExternalId(UUID platformId, String externalId) Optional~AccountEntity~
    +existsByPlatformId(UUID platformId) boolean
  }
  class AccountEntity {
    -UUID id
    -PlatformEntity platform
    -String externalId
    -String username
    -String displayName
    -String pictureUrl
    -String accessToken
    -String refreshToken
    -String scopes
    -Instant tokenIssuedAt
    -Instant expiresAt
    -Instant createdAt
    -Instant updatedAt
  }
  class Account {
    UUID id
    PlatformType platform
    String externalId
    String username
    String displayName
    String pictureUrl
    List~String~ scopes
    Instant tokenIssuedAt
    Instant expiresAt
    Instant createdAt
    Instant updatedAt
    +status() AccountStatus
  }
  class OAuthStateRepository {
    <<interface>>
    +deleteByState(String state) long
  }
  class OAuthStateEntity {
    -String state
    -PlatformEntity platform
    -Instant expiresAt
  }
  AccountRepository --> AccountJpaRepository
  AccountRepository ..> Account
  AccountJpaRepository --> AccountEntity
  OAuthStateRepository --> OAuthStateEntity
```

`AccountEntity` and `OAuthStateEntity` refer to `PlatformEntity`, so the database enforces the foreign keys.

### UI
`social-publisher-ui`: `App` (API key, sections, sign-in result), `views/Connect`, `views/Admin`, `api.ts` (the only code that calls the API).

### Sign-in, step by step
```mermaid
sequenceDiagram
  participant B as Browser
  participant F as AuthFilter
  participant L as LoginController
  participant S as SignInServiceImpl
  participant C as PlatformClient
  participant P as Platform
  participant D as Database
  B->>F: POST /api/platforms/{platform}/connect
  F->>F: authenticate, 401 stops here
  F->>L: startSignIn(platform)
  L->>S: start(platform)
  S->>S: registered and enabled
  S->>D: save state
  S->>C: authorizationUrl(state, redirectUri)
  L-->>B: authorization_url and oauth_state cookie
  B->>P: sign in and approve
  P-->>B: redirect to /callback/{platform}
  B->>L: GET /callback (not filtered)
  L->>S: complete(platform, code, state, error, cookieState)
  S->>D: state matches the cookie, delete it
  S->>C: exchangeCode(code, redirectUri)
  C->>P: get token
  S->>C: accounts(tokens)
  C->>P: who is this, what was granted
  S->>S: required permissions granted
  S->>D: save accounts, tokens encrypted
  L-->>B: 302 to the page with the result
```

### Calls per platform
| Platform | Token | Account and permissions | Permissions required |
|---|---|---|---|
| Instagram | `oauth/access_token`, then `oauth/access_token` again (`fb_exchange_token`) for the 60-day token | `debug_token`, `me/accounts` (every result page) | `instagram_basic`, `instagram_content_publish`, `pages_show_list`, `pages_read_engagement` |
| YouTube | `token` | `channels?mine=true`; `scope` in the token response | `youtube.force-ssl` |
| LinkedIn | `accessToken` | `v2/userinfo`; `scope` in the token response | `openid`, `profile`, `w_member_social` |

Payloads: [knowledgebase](../knowledgebase/curl/). Renewing tokens is part of publishing, which uses them.

## Unit tests
JUnit, Mockito and AssertJ, in the module of the class under test. API level cases are in [test](test.md).

| Class | Cases |
|---|---|
| `AuthFilter` | Unauthorized: `401` body written, chain not called. Authorized: chain called. Paths outside `/api/` skipped |
| `ApiKeyAuthenticator` | Right, wrong, missing and empty key; no start without `APP_API_KEY` |
| `TokenCipher` | Decrypts what it encrypted; different output each time; altered text or wrong key fails |
| `PlatformType` | Any case accepted; unknown name rejected |
| Definitions | Each returns the keys, post types and operations in the table above |
| `PlatformServiceImpl` | Missing key; duplicate; secret never returned; enable clears the message; delete refused with accounts |
| `PlatformRepository` | `app_config` is encrypted in the table and reads back the same |
| `AccountRepository` | Tokens are encrypted in the table; same account updates one row |
| `SignInServiceImpl` | Every `SignInResult`; `state` used once and ignored after 10 minutes; nothing saved on failure |
| `PlatformClientFactory` | Client kept; rebuilt after `updated_at` changes |
| Each `PlatformClient` | Authorization URL; request and response of token and account calls; platform error |
| `Account` | `EXPIRED` only when expired with no refresh token |
| `ApiErrors` | Each exception to its status; `500` has the fixed message and no internal detail |
| Log masking | Tokens, secrets and codes never appear in a log line |
