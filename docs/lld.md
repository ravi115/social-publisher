# Low level design

**Status: built, except the Instagram operations section (design, for review).**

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
| Instagram | `oauth/access_token` | `debug_token`, `me/assigned_instagram_accounts` | `instagram_basic`, `instagram_content_publish` |
| YouTube | `token` | `channels?mine=true`; `scope` in the token response | `youtube.force-ssl` |
| LinkedIn | `accessToken` | `v2/userinfo`; `scope` in the token response | `openid`, `profile`, `w_member_social` |

Payloads: [knowledgebase](../knowledgebase/curl/). Renewing tokens is part of publishing, which uses them.

## Instagram operations

**Status: design, for review.** Contract: [api](api.md#platform-operations). Table: [database](database.md#instagram-operations). Flow and pools: [architecture](architecture.md#instagram-operations).

### Controllers and services
`InstagramController` implements the generated `InstagramApi`, `UploadController` the generated `UploadApi`. They convert and call the service; no logic.

```mermaid
classDiagram
  class InstagramController {
    -UploadService uploads
    -InstagramPostService posts
    +postReel(UUID id, JsonNode body) ResponseEntity
    +postImage(UUID id, JsonNode body) ResponseEntity
    +postStory(UUID id, JsonNode body) ResponseEntity
    +postCarousel(UUID id, JsonNode body) ResponseEntity
    +getPost(UUID id, String mediaId) ResponseEntity
  }
  class UploadController {
    -UploadService uploads
    +getUpload(UUID id, UUID uploadId) ResponseEntity
  }
  class UploadService {
    <<interface>>
    +accept(UUID accountId, PostType type, JsonNode request) Upload
    +get(UUID accountId, UUID uploadId) Upload
  }
  class UploadServiceImpl {
    -AccountRepository accounts
    -PlatformRepository platforms
    -UploadRepository uploads
    -List~RequestValidator~ validators
  }
  class RequestValidator {
    <<interface>>
    +platform() PlatformType
    +validate(PostType type, JsonNode request) void
  }
  class InstagramRequestValidator
  class InstagramPostService {
    <<interface>>
    +get(UUID accountId, String mediaId) JsonNode
  }
  class Upload {
    UUID accountId
    UUID id
    PlatformType platform
    PostType postType
    UploadStatus status
    String mediaId
    String permalink
    UploadError error
    Instant createdAt
    Instant updatedAt
  }
  class UploadError {
    ErrorSource source
    int status
    String detail
    Map platformError
    +of(Throwable cause)$ UploadError
    +toJson() String
  }
  class ErrorSource {
    <<enumeration>>
    PLATFORM
    NETWORK
    SERVICE
  }
  class UploadStatus {
    <<enumeration>>
    ACCEPTED
    PROCESSING
    PUBLISHING
    PUBLISHED
    FAILED
  }
  InstagramController --> UploadService
  InstagramController --> InstagramPostService
  UploadController --> UploadService
  UploadService <|.. UploadServiceImpl
  UploadServiceImpl --> RequestValidator
  RequestValidator <|.. InstagramRequestValidator
  UploadService ..> Upload
  Upload --> UploadStatus
  Upload --> UploadError
  UploadError --> ErrorSource
```

`accept` checks that the account exists, belongs to the platform in the path, is `CONNECTED`, and that the platform is enabled; then `RequestValidator` checks the required field of that type (`video_url`, `image_url`, one of the two for a story, `items` for a carousel). It saves the row as `ACCEPTED` with `next_run_at` = now and returns. It sends nothing to the platform. Another platform adds its own `RequestValidator` and `PlatformUploader`.

### Database layer
```mermaid
classDiagram
  class UploadRepository {
    -UploadJpaRepository jpa
    +save(Upload upload) Upload
    +find(UUID accountId, UUID uploadId) Optional~Upload~
    +claimDue(int limit, Instant now, Duration lease) List~UploadKey~
    +update(UploadKey key, UploadChange change) void
    +hasActive(UUID accountId) boolean
    +deleteByAccount(UUID accountId) void
    +list(UUID accountId, UploadFilter filter, Pageable page) Page~Upload~
  }
  class UploadArchiver {
    -UploadRepository uploads
    -UploadArchiveRepository archive
    +archive() void
  }
  class UploadArchiveRepository {
    +moveFinishedBefore(Instant cutoff, int batch) int
    +find(UUID accountId, UUID uploadId) Optional~Upload~
    +list(UUID accountId, UploadFilter filter, Pageable page) Page~Upload~
    +deleteByAccount(UUID accountId) void
  }
  UploadArchiver --> UploadArchiveRepository
  class UploadJpaRepository {
    <<interface>>
    +findDue(Instant now, Pageable page) List~UploadEntity~
    +claim(UUID accountId, UUID id, Instant now, Instant until) int
  }
  class UploadEntity {
    -UploadKey key
    -PostType postType
    -String request
    -UploadStatus status
    -String containerId
    -String itemContainerIds
    -String mediaId
    -String permalink
    -String error
    -int attempts
    -Instant nextRunAt
    -Instant claimedUntil
    -Instant expiresAt
    -Instant createdAt
    -Instant updatedAt
  }
  class UploadKey {
    UUID accountId
    UUID id
  }
  UploadRepository --> UploadJpaRepository
  UploadJpaRepository --> UploadEntity
  UploadEntity --> UploadKey
```

- `UploadKey` is the composite primary key (`account_id`, `id`). Every method takes the account ID; there is no lookup by `id` alone.
- `claim` is one `UPDATE ... SET claimed_until = :until WHERE account_id = :a AND id = :id AND (claimed_until IS NULL OR claimed_until < :now)`. It returns `1` for the one replica that got the row and `0` for the others. It works the same on H2, PostgreSQL and MySQL.
- `claimDue` takes rows with `next_run_at <= now` and a status that is not `PUBLISHED` or `FAILED`, skips an account that already has a claimed row, and claims them one by one.
- `update` writes the result of a step (status, ids, `next_run_at`, `attempts`, `error`) and clears `claimed_until`, in one short transaction.

`UploadArchiver.archive()` is `@Scheduled(cron = "${app.uploads.archive-cron}")`. It calls `moveFinishedBefore(now - keep-days, 500)` until it returns `0`. `moveFinishedBefore` copies a batch of `PUBLISHED` or `FAILED` rows to `upload_archive` and deletes them from `upload` in one transaction; a primary key clash means another replica did it, and the transaction is rolled back. `UploadService.get` and `list` read `upload` first, then `upload_archive`.

### Worker
```mermaid
classDiagram
  class UploadWorker {
    -UploadRepository uploads
    -AccountRepository accounts
    -Map~PlatformType,PlatformUploader~ uploaders
    -Executor virtualThreads
    -Semaphore slots
    +sweep() void
    -run(UploadKey key) void
  }
  class PlatformUploader {
    <<interface>>
    +platform() PlatformType
    +step(Upload upload, TokenSet tokens) StepResult
  }
  class InstagramUploader {
    -PlatformClientFactory clients
  }
  class StepResult {
    UploadStatus status
    UploadChange change
    Duration nextIn
  }
  class InstagramPublisher {
    <<interface>>
    +createContainer(String igUserId, Map fields, TokenSet tokens) String
    +containerStatus(String containerId, TokenSet tokens) ContainerStatus
    +publish(String igUserId, String containerId, TokenSet tokens) String
    +media(String mediaId, TokenSet tokens) JsonNode
  }
  UploadWorker --> PlatformUploader
  PlatformUploader <|.. InstagramUploader
  InstagramUploader ..> InstagramPublisher
  InstagramPublisher <|.. InstagramClient
  PlatformUploader ..> StepResult
```

- `sweep()` is `@Scheduled` (every `app.uploads.poll-seconds`, default 5). It claims due rows and starts `run` for each on a virtual thread, if a slot is free (`app.uploads.max-concurrent`, default 50).
- `run` reads the row and the account's token, calls `step` once, and saves the result. It holds no database connection while `step` calls the platform.
- `InstagramClient` gets the four `InstagramPublisher` methods. They send the caller's fields unchanged, add `media_type`, and use the shared `RestClient`.

### States and steps
```mermaid
stateDiagram-v2
  [*] --> ACCEPTED: POST saved
  ACCEPTED --> PROCESSING: container created, id saved
  PROCESSING --> PROCESSING: IN_PROGRESS, look again later
  PROCESSING --> PUBLISHING: FINISHED
  PUBLISHING --> PUBLISHED: media id and link saved
  ACCEPTED --> FAILED: platform 4xx
  PROCESSING --> FAILED: ERROR, EXPIRED or 24 hours passed
  PUBLISHING --> FAILED: platform 4xx
  PUBLISHED --> [*]
  FAILED --> [*]
```

What one step does, and what recovery does when it finds the row in that status:

| Status | Step | If the server died during it |
|---|---|---|
| `ACCEPTED` | Create the container (carousel: each missing item, then the whole post). Save its ID. Next: `PROCESSING` | Create again. At worst one unused container, which Instagram drops after 24 hours |
| `PROCESSING` | `GET` the container's `status_code`. `FINISHED`: next `PUBLISHING`. `IN_PROGRESS`: look again in `app.uploads.check-seconds` (default 10). `ERROR` or `EXPIRED`: `FAILED` | Nothing is lost; the check just runs again |
| `PUBLISHING` | Save the status first, then call `media_publish`, then read the link, save `PUBLISHED` | Ask Instagram for the container's `status_code` first. `PUBLISHED`: do not publish; save the result. Anything else: publish |

Publishing is the only step that must not run twice, and it is the only one that checks first. A timeout or `5xx` sets `attempts + 1` and `next_run_at` a little later (10 s, then 30 s, 90 s, 4.5 min, 13.5 min); the sixth failure is `FAILED`. A `4xx` is `FAILED` at once with the platform's error.

**Open point:** after a crash between Instagram publishing and our saving the result, the container's `status_code` says `PUBLISHED` but not the post ID. Meta's pages do not say whether the container returns it. To be checked before code: if not, the post is found in the account's recent posts by its container.

**Errors.** `UploadError.of` turns what a step caught into the stored error: a platform refusal (`PlatformCallException`) is `PLATFORM`, a timeout or connection failure is `NETWORK`, anything else is `SERVICE` with a fixed short `detail`. The cause, with its stack trace, is logged and never stored. Cut and size rules: [database](database.md#error-rules); `toJson` always returns valid JSON of at most 2,000 characters.

### Configuration
| Key | Default | Does |
|---|---|---|
| `app.uploads.poll-seconds` | 5 | How often a replica looks for due uploads |
| `app.uploads.check-seconds` | 10 | Wait between checks of a processing container |
| `app.uploads.max-concurrent` | 50 | Steps running at once on one replica |
| `app.uploads.lease-seconds` | 120 | How long a claimed row stays held if the replica dies |
| `app.uploads.keep-days` | 30 | Finished uploads older than this are moved to `upload_archive` |
| `app.uploads.archive-cron` | `0 0 3 * * *` | When the move runs (daily, 03:00) |
| `spring.datasource.hikari.maximum-pool-size` | 10 | The one database pool |

Meta's guide suggests checking a container once a minute; 10 seconds worked in the test on 2026-12-19, and the value is configurable.

### Threads and pools
- **Java 25, Spring Boot 4.2.0, Tomcat 11** (WAR in `tomcat:11.0-jre25-temurin`). `application.yml` already has `spring.threads.virtual.enabled: true`: Spring's executors and scheduler use virtual threads, also in a WAR. Tomcat's own request threads are not changed by it (that would be `useVirtualThreads` on the Tomcat executor in `server.xml`); uploads do not run on them.
- Java 24 and later no longer pin a virtual thread inside `synchronized` code, so a blocking platform call is cheap.
- **One `DataSource`** (HikariCP) for every table. Virtual threads can outnumber its connections, so steps keep transactions short and take no connection while a platform call runs.
- **One shared `RestClient`** (in `PlatformClientFactory`) for every platform call.

**Library check.** `db-scheduler` 17.3.0 has a Spring Boot 4 starter (Java 17+), but its database list does not include H2, our default, and it would add a second table beside `upload`. So the design above keeps the schedule in `upload` itself (`next_run_at`, `claimed_until`), which works on H2, PostgreSQL and MySQL alike. If H2 stops being the default, `db-scheduler` could replace `claimDue` and `sweep`.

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
| `UploadServiceImpl` | Unknown account; account of another platform; not `CONNECTED`; platform disabled; row saved `ACCEPTED` and nothing sent |
| `InstagramRequestValidator` | Required field per type; story with neither or both of image and video; carousel with 1 or 21 items |
| `UploadRepository` | One replica wins a claim; a claimed row is skipped until the lease ends; no lookup without the account ID; same `id` under another account is not found |
| `UploadWorker` | Each status runs its step; a failing step leaves the row retryable; slot limit respected; one running step per account |
| `InstagramUploader` | Create, check and publish calls with the caller's fields unchanged; `PUBLISHING` after a crash asks Instagram first and does not publish twice; `4xx` fails at once; `5xx` retries with the delays |
| `UploadArchiver` | Only `PUBLISHED` and `FAILED` rows older than `keep-days` move; unfinished rows stay; copy and delete in one transaction; a second replica running at once creates no duplicate; `get` and `list` find archived uploads |
| `UploadError` | Platform, network and service failures get the right `source`; no stack trace or exception text in any `detail`; `detail` cut at 500 and platform texts at 300; unknown platform fields and non-JSON replies dropped; output is valid JSON of at most 2,000 characters, even for a huge reply |
