# Low level design

**Status: built, except the Uploads section (design, for review).**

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
    DOCUMENT
    ARTICLE
    POLL
    RESHARE
  }
  class Operation {
    <<enumeration>>
    PUBLISH
    GET
    LIST
    CHANGE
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
| `postTypes()` | `VIDEO` | `TEXT`, `IMAGE`, `VIDEO`, `DOCUMENT`, `ARTICLE`, `POLL`, `RESHARE` | `IMAGE`, `REEL`, `CAROUSEL`, `STORY` |
| `operations()` | `PUBLISH`, `GET`, `LIST`, `CHANGE`, `DELETE` | `PUBLISH`, `GET`, `CHANGE`, `DELETE` | `PUBLISH`, `GET`, `LIST` |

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
    #RestClient transfer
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

## Uploads

**Status: design, for review.** Contract: [api](api.md#platform-operations). Tables: [database](database.md#uploads). Flow and pools: [architecture](architecture.md#uploads).

Naming: an interface has the plain name and its implementation is `...Impl`, or is named after the platform (`InstagramUploader` implements `PlatformUploader`). Controllers convert and call a service; no logic.

### Packages
One rule: a class lives in the package of its **feature**, and, if it belongs to one platform, of that **platform**. Nothing platform-specific is in a generic package and nothing generic is in a platform package. Interfaces are in `api`, implementations in `impl`, controllers in `rest`.

| Module | Package | Holds |
|---|---|---|
| `api` | `com.socialpublisher.cloud.api` | Existing: `PlatformType`, `PostType`, `Operation`, `TokenSet`, `PlatformCallException`, the exceptions |
| `api` | `...api.upload` | Generic: `Upload`, `UploadStatus`, `UploadError`, `ErrorSource`, `UploadView`, `UploadResult`, `UploadFilter`, `UploadService`, `PlatformUploader`, `StepResult`, `RequestValidator`, `PlatformUploadData` |
| `api` | `...api.instagram` | `InstagramPostService`, `InstagramPublisher`, `ContainerStatus`, `InstagramUploadData` |
| `api` | `...api.youtube` | `YouTubePostService`, `YouTubePublisher`, `ResumeState`, `YouTubeStep`, `YouTubeUploadData` |
| `api` | `...api.linkedin` | `LinkedInPostService`, `LinkedInPublisher`, `FileTarget`, `VideoTarget`, `UploadFile`, `Part`, `LinkedInStep`, `LinkedInUploadData` |
| `impl` | `...impl.upload` | Generic: `UploadServiceImpl`, `UploadWorker`, `RetryPolicy`, `UploadRepository`, `UploadRepositoryImpl`, `UploadJpaRepository`, `UploadEntity`, `UploadKey`, `UploadChange`, `PlatformUploadRepository` |
| `impl` | `...impl.instagram` | `InstagramUploader`, `InstagramRequestValidator`, `InstagramPostServiceImpl`, `InstagramUploadRepository`, `InstagramUploadJpaRepository`, `InstagramUploadEntity` |
| `impl` | `...impl.youtube` | The same set for YouTube |
| `impl` | `...impl.linkedin` | The same set for LinkedIn |
| `impl` | `...impl.file` | `FileSource` (reads the caller's file link; used by YouTube and LinkedIn) |
| `impl` | `...impl.client` | Existing: `AbstractPlatformClient`, `PlatformClientFactory`, `InstagramClient`, `YouTubeClient`, `LinkedInClient`. They now also implement the `...Publisher` interfaces |
| `impl` | `...impl.config` | Existing `AppProperties`, `TokenCipher`; new `UploadProperties` (`app.uploads.*`), `HttpProperties` (`app.http.*`), `HttpClientConfig` (the pool) |
| `rest` | `...rest.upload` | `UploadController` |
| `rest` | `...rest.instagram`, `.youtube`, `.linkedin` | `InstagramController`, `YouTubeController`, `LinkedInController` |
| `api-test` | `...apitest` | The Karate runner; features in `features/upload`, `features/instagram`, `features/youtube`, `features/linkedin`; the mock in `mock/` |

Tests mirror the package of the class they test. A class in `impl.youtube` never imports from `impl.linkedin`, and the generic `impl.upload` never imports a platform package: it reaches a platform only through `PlatformUploader`.

### Environments and configuration
The same image runs in two environments, chosen by the Spring profile (`SPRING_PROFILES_ACTIVE`, default `prod`). Nothing else changes between them: no code, no switch in a class.

| | `prod` (default) | `qa` |
|---|---|---|
| Configuration | `application.yml` | `application.yml`, then `application-qa.yml` on top |
| Database | `DB_URL`; default H2 file in `/data` | `DB_URL` of its own throwaway PostgreSQL or MySQL container; without one, in-memory H2 (`jdbc:h2:mem:qa`), so QA can never open a production database file |
| Platform URLs | The real ones | The Karate mock (`APP_<PLATFORM>_*_URL`) |
| Files | The caller's real links | Links on LocalStack S3, or on the mock |
| `app.uploads.*` timers | Defaults | A few seconds: `poll-seconds` 1, `check-seconds` 1, `lease-seconds` 6; `chunk-mb` 1 so a part is small |
| `app.uploads.require-https` | `true`: a file link must be `https` | `false`: the mock and LocalStack serve `http` |
| Keys | The owner's | Throwaway test keys, never the owner's |
| Log level | `INFO` | `DEBUG` for `com.socialpublisher` |

The application never talks to S3: a file is only a URL to it. LocalStack is part of the test setup, not of the code. How a release moves from QA to production: [test](test.md#from-qa-to-production).

### Controllers and services
`InstagramController`, `YouTubeController` and `LinkedInController` implement the generated `InstagramApi`, `YouTubeApi` and `LinkedInApi`; `UploadController` implements `UploadApi`.

```mermaid
classDiagram
  class InstagramController {
    -UploadService uploads
    -InstagramPostService posts
    +postReel(UUID id, JsonNode body) ResponseEntity
    +postImage(UUID id, JsonNode body) ResponseEntity
    +postStory(UUID id, JsonNode body) ResponseEntity
    +postCarousel(UUID id, JsonNode body) ResponseEntity
    +listPosts(UUID id, Integer limit, String after) ResponseEntity
    +getPost(UUID id, String postId) ResponseEntity
  }
  class YouTubeController {
    -UploadService uploads
    -YouTubePostService posts
    +postVideo(UUID id, Boolean notifySubscribers, JsonNode body) ResponseEntity
    +listVideos(UUID id, Integer maxResults, String pageToken) ResponseEntity
    +getVideo(UUID id, String videoId) ResponseEntity
    +changeVideo(UUID id, String videoId, JsonNode body) ResponseEntity
    +deleteVideo(UUID id, String videoId) ResponseEntity
  }
  class LinkedInController {
    -UploadService uploads
    -LinkedInPostService posts
    +postText(UUID id, JsonNode body) ResponseEntity
    +postImages(UUID id, JsonNode body) ResponseEntity
    +postVideo(UUID id, JsonNode body) ResponseEntity
    +postDocument(UUID id, JsonNode body) ResponseEntity
    +postArticle(UUID id, JsonNode body) ResponseEntity
    +postPoll(UUID id, JsonNode body) ResponseEntity
    +postReshare(UUID id, JsonNode body) ResponseEntity
    +getPost(UUID id, String postId) ResponseEntity
    +changePost(UUID id, String postId, JsonNode body) ResponseEntity
    +deletePost(UUID id, String postId) ResponseEntity
  }
  class UploadController {
    -UploadService uploads
    +getUpload(UUID id, UUID uploadId) ResponseEntity
    +listUploads(UUID id, UploadFilter filter, Pageable page) ResponseEntity
  }
  class UploadService {
    <<interface>>
    +accept(UUID accountId, PlatformType platform, PostType type, JsonNode request) Upload
    +get(UUID accountId, UUID uploadId) UploadView
    +list(UUID accountId, UploadFilter filter, Pageable page) Page~UploadView~
  }
  class UploadServiceImpl {
    -AccountRepository accounts
    -PlatformRepository platforms
    -UploadRepository uploads
    -Map~PlatformType,RequestValidator~ validators
    -Map~PlatformType,PlatformUploader~ uploaders
  }
  class RequestValidator {
    <<interface>>
    +platform() PlatformType
    +validate(PostType type, JsonNode request) void
  }
  class InstagramRequestValidator
  class YouTubeRequestValidator
  class LinkedInRequestValidator
  class InstagramPostService {
    <<interface>>
    +list(UUID accountId, Integer limit, String after) JsonNode
    +get(UUID accountId, String postId) JsonNode
  }
  class YouTubePostService {
    <<interface>>
    +list(UUID accountId, Integer maxResults, String pageToken) JsonNode
    +get(UUID accountId, String videoId) JsonNode
    +change(UUID accountId, String videoId, JsonNode body) JsonNode
    +delete(UUID accountId, String videoId) void
  }
  class LinkedInPostService {
    <<interface>>
    +get(UUID accountId, String postId) JsonNode
    +change(UUID accountId, String postId, JsonNode body) void
    +delete(UUID accountId, String postId) void
  }
  InstagramController --> UploadService
  YouTubeController --> UploadService
  LinkedInController --> UploadService
  UploadController --> UploadService
  InstagramController --> InstagramPostService
  YouTubeController --> YouTubePostService
  LinkedInController --> LinkedInPostService
  UploadService <|.. UploadServiceImpl
  UploadServiceImpl --> RequestValidator
  RequestValidator <|.. InstagramRequestValidator
  RequestValidator <|.. YouTubeRequestValidator
  RequestValidator <|.. LinkedInRequestValidator
```

`accept` checks that the account exists, belongs to the platform in the path, is `CONNECTED`, and that the platform is enabled; then that platform's `RequestValidator` checks the fields that name files and the required field of the type. It saves the row as `ACCEPTED` with `next_run_at` = now and returns. It sends nothing to the platform. `get` reads `upload` and asks the platform's `PlatformUploader.result` for `post_id` and `permalink`.

The `...PostService` classes are single calls to the platform with the account's token (`InstagramPublisher.media`, `InstagramPublisher.recentMedia`, `YouTubePublisher.uploads`, `video`, `update`, `delete`, `LinkedInPublisher.post`, `changePost`, `deletePost`). They create no upload row. `YouTubePostService.change` sets `id` from the path and `part` from the parts present in the body.

### The data
```mermaid
classDiagram
  class Upload {
    UUID accountId
    UUID id
    PlatformType platform
    PostType postType
    JsonNode request
    UploadStatus status
    UploadError error
    int attempts
    Instant nextRunAt
    Instant claimedUntil
    Instant createdAt
    Instant updatedAt
  }
  class UploadView {
    Upload upload
    UploadResult result
  }
  class UploadResult {
    String postId
    String permalink
  }
  class UploadStatus {
    <<enumeration>>
    ACCEPTED
    PROCESSING
    PUBLISHING
    PUBLISHED
    FAILED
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
  class PlatformUploadData {
    <<interface>>
    +accountId() UUID
    +uploadId() UUID
    +postId() String
    +permalink() String
  }
  class InstagramUploadData {
    String containerId
    List itemContainerIds
    String mediaId
    String permalink
  }
  class YouTubeUploadData {
    UploadStep step
    String uploadUri
    long fileSize
    String videoId
    String permalink
  }
  class LinkedInUploadData {
    UploadStep step
    List~UploadFile~ files
    String postUrn
    String permalink
  }
  class UploadFile {
    String kind
    String url
    String urn
    String uploadUrl
    long size
    List~Part~ parts
    boolean done
  }
  UploadView --> Upload
  UploadView --> UploadResult
  Upload --> UploadStatus
  Upload --> UploadError
  UploadError --> ErrorSource
  PlatformUploadData <|.. InstagramUploadData
  PlatformUploadData <|.. YouTubeUploadData
  PlatformUploadData <|.. LinkedInUploadData
  LinkedInUploadData --> UploadFile
```

`Upload` is the whole `upload` row as a plain object. It is what a `PlatformUploader` is given. `PlatformUploadData` is one row of a platform table; `postId()` is `mediaId`, `videoId` or `postUrn`.

### Database layer
```mermaid
classDiagram
  class UploadRepository {
    <<interface>>
    +save(Upload upload) Upload
    +find(UUID accountId, UUID uploadId) Optional~Upload~
    +claimDue(int limit, Instant now, Duration lease) List~UploadKey~
    +update(UploadKey key, UploadChange change) void
    +hasActive(UUID accountId) boolean
    +deleteByAccount(UUID accountId) void
    +list(UUID accountId, UploadFilter filter, Pageable page) Page~Upload~
  }
  class UploadRepositoryImpl {
    -UploadJpaRepository jpa
  }
  class PlatformUploadRepository~T~ {
    <<interface>>
    +find(UUID accountId, UUID uploadId) Optional~T~
    +save(T data) T
  }
  class InstagramUploadRepository
  class YouTubeUploadRepository
  class LinkedInUploadRepository
  class UploadJpaRepository {
    <<interface>>
    +findDue(Instant now, Pageable page) List~UploadEntity~
    +claim(UUID accountId, UUID id, Instant now, Instant until) int
    +lockActive(UUID accountId, Collection done) List~UploadEntity~
  }
  class UploadEntity {
    -UploadKey key
    -PlatformType platform
    -PostType postType
    -String request
    -UploadStatus status
    -String error
    -int attempts
    -Instant nextRunAt
    -Instant claimedUntil
    -Instant createdAt
    -Instant updatedAt
  }
  class UploadKey {
    UUID accountId
    UUID id
  }
  UploadRepository <|.. UploadRepositoryImpl
  UploadRepositoryImpl --> UploadJpaRepository
  UploadJpaRepository --> UploadEntity
  UploadEntity --> UploadKey
  PlatformUploadRepository <|.. InstagramUploadRepository
  PlatformUploadRepository <|.. YouTubeUploadRepository
  PlatformUploadRepository <|.. LinkedInUploadRepository
```

- `UploadRepositoryImpl` is the database operations on the `upload` table. Each platform repository does the same for its own table, with its own entity and JPA repository (`InstagramUploadEntity`, `YouTubeUploadEntity`, `LinkedInUploadEntity`); a platform repository never reads another platform's table.
- `UploadKey` is the composite primary key (`account_id`, `id`). Every method takes the account ID; there is no lookup by `id` alone.
- `claim` is one `UPDATE ... SET claimed_until = :until WHERE account_id = :a AND id = :id AND (claimed_until IS NULL OR claimed_until < :now)`. It returns `1` for the one replica that got the row and `0` for the others. It works the same on H2, PostgreSQL and MySQL.
- `claimDue` takes rows with `next_run_at <= now` and a status that is not `PUBLISHED` or `FAILED`, and claims them one by one. Each claim first locks the account's unfinished rows (`lockActive`, `SELECT ... FOR UPDATE`) and skips the row if one of them is held, so two replicas never hold two rows of one account.
- `update` writes the result of a step (status, `next_run_at`, `attempts`, `error`) and clears `claimed_until`, in one short transaction.

### Worker and uploaders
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
    +step(Upload upload, UploadContext context) StepResult
    +result(Upload upload) Optional~UploadResult~
  }
  class InstagramUploader {
    -InstagramUploadRepository data
    -InstagramPublisher client
  }
  class YouTubeUploader {
    -YouTubeUploadRepository data
    -YouTubePublisher client
    -FileSource files
  }
  class LinkedInUploader {
    -LinkedInUploadRepository data
    -LinkedInPublisher client
    -FileSource files
  }
  class StepResult {
    UploadStatus status
    Duration nextIn
  }
  class InstagramPublisher {
    <<interface>>
    +createContainer(String igUserId, Map fields, TokenSet tokens) String
    +containerStatus(String containerId, TokenSet tokens) ContainerStatus
    +publish(String igUserId, String containerId, TokenSet tokens) String
    +media(String mediaId, TokenSet tokens) JsonNode
    +recentMedia(String igUserId, Integer limit, String after, TokenSet tokens) JsonNode
  }
  class YouTubePublisher {
    <<interface>>
    +start(JsonNode body, long size, String type, boolean notify, TokenSet tokens) String
    +received(String uploadUri, long size, TokenSet tokens) ResumeState
    +send(String uploadUri, InputStream bytes, long first, long last, long size, TokenSet tokens) ResumeState
    +setCover(String videoId, InputStream image, String type, TokenSet tokens) void
    +uploads(Integer maxResults, String pageToken, TokenSet tokens) JsonNode
    +video(String videoId, TokenSet tokens) JsonNode
    +update(String videoId, JsonNode body, TokenSet tokens) JsonNode
    +delete(String videoId, TokenSet tokens) void
  }
  class LinkedInPublisher {
    <<interface>>
    +initImage(String owner, TokenSet tokens) FileTarget
    +initDocument(String owner, TokenSet tokens) FileTarget
    +initVideo(String owner, long size, boolean cover, boolean captions, TokenSet tokens) VideoTarget
    +put(String uploadUrl, InputStream bytes, long length, TokenSet tokens) String
    +finishVideo(String urn, String token, List etags, TokenSet tokens) void
    +fileStatus(String urn, TokenSet tokens) String
    +createPost(JsonNode body, TokenSet tokens) String
    +post(String urn, TokenSet tokens) JsonNode
    +changePost(String urn, JsonNode patch, TokenSet tokens) void
    +deletePost(String urn, TokenSet tokens) void
  }
  class FileSource {
    +size(String url) long
    +type(String url) String
    +open(String url, long first, long last) InputStream
  }
  UploadWorker --> PlatformUploader
  PlatformUploader <|.. InstagramUploader
  PlatformUploader <|.. YouTubeUploader
  PlatformUploader <|.. LinkedInUploader
  PlatformUploader ..> StepResult
  InstagramUploader ..> InstagramPublisher
  YouTubeUploader ..> YouTubePublisher
  LinkedInUploader ..> LinkedInPublisher
  YouTubeUploader ..> FileSource
  LinkedInUploader ..> FileSource
  InstagramPublisher <|.. InstagramClient
  YouTubePublisher <|.. YouTubeClient
  LinkedInPublisher <|.. LinkedInClient
```

- `sweep()` is `@Scheduled` (every `app.uploads.poll-seconds`, default 5). It claims due rows and starts `run` for each on a virtual thread, if a slot is free (`app.uploads.max-concurrent`, default 50).
- `run` reads the `Upload` and the account's token, calls the platform's `step(upload, tokens)` once, and saves the `StepResult` on `upload`. It holds no database connection while `step` calls the platform. While a step runs, the worker pushes `claimed_until` forward every `lease-seconds / 4`, so a long step (a 100 MB document is one request) keeps its hold, and the hold lapses only if the replica dies. The worker knows nothing about any platform.
- A `step` saves its own platform row **before** it returns, the moment a platform call gives it something worth keeping (a container, an upload address, a part's ETag, the post ID). The `upload` row is saved after. A crash between the two leaves the platform row ahead, and the next step reads it first, so nothing is repeated that was already done.
- `InstagramClient`, `YouTubeClient` and `LinkedInClient` implement the `...Publisher` interfaces on the shared pool (`http` for calls, `transfer` for file bytes) ([platform clients](#platform-clients)). They send the caller's fields unchanged, add only what the platform needs (`media_type`, `author`, `lifecycleState`), and turn a platform error into `PlatformCallException`.
- `FileSource` is the only way a file enters the service, and it never holds more than one piece. It works with any host, because a pre-signed link (S3, R2) is signed for `GET` only, so `HEAD` would be refused. **Size and type:** a `GET` with `Range: bytes=0-0`; the total is in `Content-Range`. A host that ignores `Range` answers `200`, and `Content-Length` is the size; the connection is closed. **A piece:** a `GET` with `Range`. If the host answers `200` instead of `206`, the piece is read from the start and the bytes before it are skipped. A link that gives no size is refused with `400`: YouTube and LinkedIn both need the size before the first byte.
  **Redirects:** if the link answers with a redirect, `FileSource` follows it itself, at most 5 hops, then fails. **Aborting:** closing a partial read cuts the connection instead of downloading the rest.

### States and steps
```mermaid
stateDiagram-v2
  [*] --> ACCEPTED: POST saved
  ACCEPTED --> PROCESSING: platform has the upload, IDs saved
  PROCESSING --> PROCESSING: file piece sent, or platform still working
  PROCESSING --> PUBLISHING: files ready (Instagram, LinkedIn)
  PROCESSING --> PUBLISHED: last byte arrived (YouTube, no cover)
  PUBLISHING --> PUBLISHED: post ID and link saved
  ACCEPTED --> FAILED: platform 4xx
  PROCESSING --> FAILED: platform error or expired
  PUBLISHING --> FAILED: platform 4xx, or result unknown
  PUBLISHED --> [*]
  FAILED --> [*]
```

Every step reads the platform's row first and does what is next. A timeout or `5xx` sets `attempts + 1` and `next_run_at` a little later (10 s, then 30 s, 90 s, 4.5 min, 13.5 min); the sixth failure is `FAILED`. A `4xx` is `FAILED` at once with the platform's error. The one exception is LinkedIn's publish call, which is never repeated (below).

#### Instagram
| Status | Step | If the server died during it |
|---|---|---|
| `ACCEPTED` | Create the container (carousel: each missing item, then the whole post). Save its ID. Next: `PROCESSING` | Create again. At worst one unused container, which Instagram drops after 24 hours |
| `PROCESSING` | `GET` the container's `status_code`. `FINISHED`: next `PUBLISHING`. `IN_PROGRESS`: look again in `app.uploads.check-seconds` (default 10). `ERROR` or `EXPIRED`: `FAILED` | Nothing is lost; the check just runs again |
| `PUBLISHING` | Save the status first, then call `media_publish`, read the link, save `media_id` and `permalink`, `PUBLISHED` | Ask Instagram for the container's `status_code` first. `PUBLISHED`: do not publish; save `PUBLISHED` (see below). Anything else: publish |

**A crash after Instagram published.** The case: `media_publish` made the post and returned its ID, and the server died before saving it. On restart the row says `PUBLISHING`.
1. We ask Instagram for the container. Its `status_code` says `PUBLISHED`, so the post exists and **we do not publish again**. No duplicate.
2. The container does not return the post's ID, so we save the upload as `PUBLISHED` with no `post_id` and no `permalink`. The status call says it is published.
3. The caller who wants the ID lists the account's posts ([API](api.md#list-posts)) and picks the post by its caption.

We do not search for the post ourselves. The upload ID is the caller's key; the post ID is a convenience that is usually there.

#### YouTube
The file moves in pieces of at most `app.uploads.chunk-mb` (a multiple of 256 KB, as YouTube requires), one piece per step. A video can be gigabytes; one piece per step means a crash loses at most one piece.

| Status, `step` | Step | If the server died during it |
|---|---|---|
| `ACCEPTED` | Read the source's size and type (`FileSource`). Start the upload at YouTube with the caller's fields (without `video_url`, `thumbnail_url`). Save `upload_uri` and `file_size`. Next: `PROCESSING`, `SEND` | Start again. A started upload that is never filled makes no video |
| `PROCESSING`, `SEND` | Ask YouTube how many bytes it has. Read the next piece from the source and send it. After the last piece YouTube answers with the video: save `video_id` and `permalink`. No cover asked: `PUBLISHED`. Cover asked: step `PROCESSING` | Ask again and send from the byte YouTube has. A piece sent twice is the same bytes at the same place. If the file had already arrived, YouTube answers with the same video again |
| `PROCESSING`, `PROCESSING` | `GET` the video. `processingStatus` `succeeded`: step `COVER`. `failed`, `terminated`, or `uploadStatus` `failed` or `rejected`: `FAILED` with the reason. Else look again in `check-seconds` | Nothing is lost |
| `PROCESSING`, `COVER` | Read the cover from `thumbnail_url`, set it at YouTube. `PUBLISHED` | Set it again; the same picture replaces itself |

If the cover fails, the upload is `FAILED` but `post_id` is still set: the video exists and the caller can see it.

#### LinkedIn
| Status, `step` | Step | If the server died during it |
|---|---|---|
| `ACCEPTED` | From the request, list the files the post needs and ask LinkedIn for an upload address for each one that has none. Save `files`. Next: `PROCESSING`, `FILES`. No files (text, poll, reshare): straight to `PUBLISHING` | Ask again for the ones not saved; an address that is never used is harmless |
| `PROCESSING`, `FILES` | Send the next file that is not `done` (an image or document in one request, a video in parts of at most `chunk-mb`, saving each part's ETag). After the last part of a video: finish the upload, send the cover and captions. Next: `WAIT` for a video, otherwise `PUBLISHING` | Send again from the first part not saved: the same bytes to the same address are harmless |
| `PROCESSING`, `WAIT` | `GET` the video. `AVAILABLE`: `PUBLISHING`. `PROCESSING_FAILED`: `FAILED`. Else look again in `check-seconds` | Nothing is lost |
| `PUBLISHING`, `POST` | Save `step` `POSTING` first, then `POST /rest/posts` (author and `lifecycleState` added, file URNs put in `content`). Save `post_urn` from `x-restli-id` and `permalink`. `PUBLISHED` | Not sent again. See [the crash case](#a-crash-while-posting) |
| `PUBLISHING`, `POSTING` | Found on a later pass: the call may have gone out. `FAILED` with the interrupted-posting message; never sent again | The same |

#### A crash while posting
The only risky moment is the one call that makes the post. Take it in order:

| What happened | Does the post exist? | What we do |
|---|---|---|
| Server died before the call went out | No | Nothing was sent, so no duplicate |
| LinkedIn made the post and answered, we saved the ID | Yes | `PUBLISHED`. Normal |
| LinkedIn made the post, **then** the server died before saving the ID | Yes, and we do not know the ID | See below |
| The call timed out, or LinkedIn answered `5xx` | Maybe | See below |

The two "see below" cases look the same from outside as the first one: the row says `PUBLISHING` and no ID. They last a fraction of a second, so they are rare, but they happen.

- **Instagram** is asked about its container, which says whether it was published, so the post is never sent twice ([Instagram](#instagram)).
- **YouTube** has no such moment: resuming the same upload address returns the same video.
- **LinkedIn** cannot be asked: reading posts needs a permission LinkedIn gives only to approved apps, and the post call has no key that would make a repeat safe. So the rule is: **when unsure, never post again.** The upload is `FAILED` with `SERVICE` and `The upload was interrupted while posting, so we cannot tell whether LinkedIn published it. It was not sent again. If it is not on the profile, send the request again.` Sending it again is the caller's decision, as with any duplicate. The service never creates one on its own.

**Errors.** `UploadError.of` turns what a step caught into the stored error: a platform refusal (`PlatformCallException`) is `PLATFORM`, a timeout or connection failure is `NETWORK`, anything else is `SERVICE` with a fixed short `detail`. The cause, with its stack trace, is logged and never stored. Cut and size rules: [database](database.md#error-rules); `toJson` always returns valid JSON of at most 2,000 characters.

### Flows
**Accept** (what the caller waits for; no platform is called):
```mermaid
sequenceDiagram
  participant C as Caller
  participant K as Controller
  participant S as UploadServiceImpl
  participant V as RequestValidator
  participant R as UploadRepository
  C->>K: POST /accounts/{id}/youtube/videos
  K->>S: accept(accountId, YOUTUBE, VIDEO, body)
  S->>S: account exists, is YOUTUBE, CONNECTED; platform enabled
  S->>V: validate(VIDEO, body)
  S->>R: save(Upload ACCEPTED, next_run_at = now)
  S-->>K: Upload
  K-->>C: 202 upload_id
```

**One step** (any platform; the worker does not know which):
```mermaid
sequenceDiagram
  participant W as UploadWorker
  participant R as UploadRepository
  participant A as AccountRepository
  participant U as PlatformUploader
  participant D as platform repository
  participant P as Platform
  W->>R: claimDue(limit, now, lease)
  R-->>W: keys (one conditional UPDATE each)
  W->>R: find(key)
  W->>A: token of the account (decrypted)
  W->>U: step(upload, tokens)
  U->>D: find(accountId, uploadId)
  U->>P: one call, or one piece
  P-->>U: answer
  U->>D: save what the answer gave (container, address, ETag, post ID)
  U-->>W: StepResult(status, nextIn)
  W->>R: update(key, status, next_run_at, attempts), clears the hold
  Note over W,R: while the step runs, the hold is extended every lease/4
```
An exception from `step` is turned into the retry or the failure by `RetryPolicy` and `UploadError.of`; the row is updated in the same way.

**YouTube, one piece of the file:**
```mermaid
sequenceDiagram
  participant U as YouTubeUploader
  participant F as FileSource
  participant Y as YouTube
  U->>Y: PUT upload_uri, Content-Range bytes */size
  Y-->>U: 308, Range: bytes=0-N  (or 201 with the video, if already complete)
  U->>F: open(video_url, N+1, min(N+chunk, size-1))
  F-->>U: stream of those bytes from the caller's host
  U->>Y: PUT upload_uri, Content-Range bytes N+1-M/size, body = the stream
  Y-->>U: 308 (more to send) or 201 {id}
  U->>U: 201: save video_id and permalink, next step or PUBLISHED
```

**LinkedIn, a video:**
```mermaid
sequenceDiagram
  participant U as LinkedInUploader
  participant F as FileSource
  participant L as LinkedIn
  U->>L: initializeUpload(owner, size, cover?, captions?)
  L-->>U: video URN, one URL per part (first and last byte)
  Note over U: files saved in linkedin_upload
  loop each part not yet done, up to chunk-mb per step
    U->>F: open(video_url, first, last)
    U->>L: PUT part URL, body = the stream
    L-->>U: 200, ETag (saved with the part)
  end
  U->>L: finalizeUpload(video URN, token, ETags in order)
  loop until AVAILABLE
    U->>L: GET video status
  end
  U->>L: POST /rest/posts (the one call that is never repeated)
  L-->>U: 201, x-restli-id = post URN
```

### What each call sends
We send the caller's fields **unchanged** and add only this:

| Platform and call | We add or remove | From where |
|---|---|---|
| Instagram, every container | `media_type` (`REELS`, `STORIES`; none for an image); `access_token` as the bearer header | The path; the account's token |
| Instagram, carousel item | `is_carousel_item=true` | |
| Instagram, carousel parent | `media_type=CAROUSEL`, `children` = the item container IDs | `instagram_upload.item_container_ids` |
| YouTube, start | Remove `video_url`, `thumbnail_url`. `part` = the top-level keys left (`snippet`, `status`, ...). `X-Upload-Content-Length` and `-Type` | The file's size and type; query `notifySubscribers` goes on as it is |
| YouTube, change | `id` from the path; `part` = the keys in the body | |
| LinkedIn, publish | `author` = `urn:li:person:<external_id>`, `lifecycleState` = `PUBLISHED`; `content` built from the file URNs (`media`, `multiImage`, `article.thumbnail`); remove `*_url` fields. Headers `Linkedin-Version` and `X-Restli-Protocol-Version` | The account; the platform's `app_config` |
| LinkedIn, change | `$set` of the fields sent | |

### Validation
Done by each platform's `RequestValidator` before the row is saved. Only what we need to run the upload; everything else is the platform's to refuse. Every failure is `400` with the field named.

| Platform | Checked |
|---|---|
| Instagram | `reels`: `video_url`. `images`: `image_url`. `stories`: exactly one of `image_url`, `video_url`. `carousels`: `items` 2 to 20, each exactly one of the two. Every link is HTTPS |
| YouTube | `video_url` present and HTTPS; `thumbnail_url`, if present, HTTPS |
| LinkedIn | `texts`: `commentary`. `images`: `images` 1 to 20, each with `image_url`. `videos`: `video_url`. `documents`: `document_url` and `title`. `articles`: `article.source`. `polls`: `poll`. `reshares`: `reshareContext.parent`. Every link HTTPS |

### Retry
`RetryPolicy` holds the delays (10 s, 30 s, 90 s, 4.5 min, 13.5 min; `app.uploads.retry-delays`, set to 1 s each in the `qa` profile only). A step that throws a retryable error (timeout, connection failure, platform `5xx`, not LinkedIn's publish call) leaves the status as it was, sets `attempts + 1` and `next_run_at` = now + the delay. A step that succeeds sets `attempts` to `0`. The sixth failure, or any non-retryable error, is `FAILED`.

### Logging and secrets
- One line per step at `INFO`: upload ID, platform, status, step, attempt, milliseconds. Never a token, an upload address, a part URL, or the query string of a file link (a signed link is a secret).
- `request` holds the caller's file links. It is never returned by the status call, never logged, and is deleted with the upload.
- `upload_uri` (YouTube) and `files[].upload_url` (LinkedIn) are treated the same way: stored, used, never shown.
- A stack trace goes to the log only, never to the row or a response.

### Configuration
| Key | Default | Does |
|---|---|---|
| `app.uploads.poll-seconds` | 5 | How often a replica looks for due uploads |
| `app.uploads.check-seconds` | 10 | Wait between checks of something the platform is processing |
| `app.uploads.max-concurrent` | 50 | Steps running at once on one replica |
| `app.uploads.lease-seconds` | 120 | How long a claimed row stays held if the replica dies. A running step extends it every quarter of this |
| `app.http.max-total` | 200 | Connections in the pool, all hosts, per replica |
| `app.http.max-per-route` | 100 | Connections to one host |
| `app.http.time-to-live-seconds` | 600 | A connection is replaced after this, whatever its use (follows DNS changes) |
| `app.http.validate-after-inactivity-ms` | 2000 | A connection idle this long is tested before it is reused |
| `app.http.connect-timeout-seconds` | 10 | Opening a connection |
| `app.http.api-timeout-seconds` | 60 | An API call with no answer for this long is a timeout |
| `app.uploads.transfer-timeout-seconds` | 1200 | A file piece with no bytes for this long is a timeout |
| `app.uploads.require-https` | true | A file link must be `https` (false only in `qa`) |
| `app.uploads.chunk-mb` | 32 | Most file bytes one step sends (YouTube and LinkedIn video). A crash loses at most this much. One step runs per `poll-seconds`, so one upload moves at most `chunk-mb` per `poll-seconds` (32 MB per 5 s by default) |
| `spring.datasource.hikari.maximum-pool-size` | 10 | The one database pool |

**Access token.** The platform's access token for the account; `UploadContexts` renews it with the refresh token (`PlatformClient.refresh`, YouTube only) when it expires within 2 minutes, then saves it.
**Errors.** A platform refusal (4xx) on a direct call comes back with the platform's own status and message, no answer or a platform 5xx is `502`; a bad request is `400` naming the fields as the caller wrote them.
**Linkage errors.** A step that dies on one is stored as `FAILED` with a fixed message, never left held.
**Tests.** `FEATURES=classpath:features/<path>.feature ./api-test/run.sh` runs one feature.

Meta's guide suggests checking a container once a minute; 10 seconds worked in the test on 2026-12-19, and the value is configurable. If a hold is ever lost while a step is sending, a second replica may repeat that piece; for YouTube and LinkedIn that is the same bytes to the same place, so it does no harm.

### Threads and pools
- **Java 25, Spring Boot 4.2.0, Tomcat 11** (WAR in `tomcat:11.0-jre25-temurin`). `application.yml` already has `spring.threads.virtual.enabled: true`: Spring's executors and scheduler use virtual threads, also in a WAR. Tomcat's own request threads are not changed by it (that would be `useVirtualThreads` on the Tomcat executor in `server.xml`); uploads do not run on them.
- Java 24 and later no longer pin a virtual thread inside `synchronized` code, so a blocking platform call is cheap.
- **One `DataSource`** (HikariCP) for every table. Virtual threads can outnumber its connections, so steps keep transactions short and take no connection while a platform call runs.
- **One pooled HTTP client, two `RestClient`s** (`HttpClientConfig` in `impl.config` builds the pool; `PlatformClientFactory` builds the `RestClient`s). The JDK `HttpClient` cannot size or limit its pool, so Apache HttpClient 5 is used: one `PoolingHttpClientConnectionManager` shared by every call, with the values in the table below. The first `RestClient` is for API calls, the second for file bytes (reading the caller's link, sending a piece). Both use the same pool, so a connection to one host is reused by every step.
  - **Sizing.** A step holds one connection; a file piece holds two at once (the read of the caller's host and the send to the platform). At most `app.uploads.max-concurrent` (50) steps run per replica, so 100 connections are the most needed at once. Total 200 and 100 per host leave room for the health check and the sign-in calls. All Instagram calls go to one host, which is why the per-host limit is not small.
  - **Keep-alive.** A connection is reused as long as the server allows (its `Keep-Alive` header, else 5 minutes) up to `time-to-live-seconds`. After `validate-after-inactivity-ms` of silence it is tested before use, so a connection the server closed is replaced and never fails a request.
  - **Timeouts** count time with no bytes, so a file of several GB is not cut while it moves: connect 10 s, wait for a free connection 30 s, API call 60 s without an answer, file piece 20 minutes without bytes. Nothing is timed out from our side while data flows.
  - YouTube's "how many bytes do you have" question (`received`) carries no bytes, so it is an API call (60 s), not a file piece.
  - **No automatic retry** (`disableAutomaticRetries`). A request the client retried by itself could make a second post. Retrying is the worker's decision only.
  - To be confirmed when coding: the timeout and retry settings behave as described with the Spring Boot 4.2 request factory for Apache HttpClient 5.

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
| `HttpClientConfig` | Pool sizes and timeouts as configured; one pool behind both `RestClient`s; automatic retries off; a connection the server closed is replaced before use |
| Each `PlatformClient` | Authorization URL; request and response of token and account calls; platform error; YouTube's `received` goes on the API client, a piece on the file client |
| `Account` | `EXPIRED` only when expired with no refresh token |
| `ApiErrors` | Each exception to its status; `500` has the fixed message and no internal detail |
| Log masking | Tokens, secrets and codes never appear in a log line |
| `UploadServiceImpl` | Unknown account; account of another platform; not `CONNECTED`; platform disabled; row saved `ACCEPTED` and nothing sent; `get` returns the row with `post_id` and `permalink` from the platform's table |
| `InstagramRequestValidator` | Required field per type; story with neither or both of image and video; carousel with 1 or 21 items |
| `YouTubeRequestValidator` | `video_url` required; `video_url` and `thumbnail_url` must be HTTPS; privacy left out is allowed |
| `LinkedInRequestValidator` | Required field per type (`commentary`, `images` 1 to 20, `video_url`, `document_url` with `title`, `article.source`, `poll`, `reshareContext.parent`); every file link HTTPS |
| `UploadRepositoryImpl` | One replica wins a claim; two replicas claiming two rows of one account at once take only one; a claimed row is skipped until the lease ends; no lookup without the account ID; same `id` under another account is not found |
| Platform upload repositories | Each saves and reads only its own table; deleting an upload deletes its platform row |
| `UploadWorker` | Each status runs the platform's step; a failing step leaves the row retryable; slot limit respected; one running step per account; knows no platform |
| `InstagramUploader` | Create, check and publish calls with the caller's fields unchanged; `PUBLISHING` after a crash asks Instagram first and does not publish twice; container `PUBLISHED` after a crash ends `PUBLISHED` with no `post_id`; `4xx` fails at once; `5xx` retries with the delays |
| `YouTubeUploader` | Start without our two fields; one piece per step; resumes from the byte YouTube reports; finished upload answered again gives the same video; cover set only after `succeeded`; cover failure keeps `post_id` |
| `LinkedInUploader` | Files listed and addresses saved; each part's ETag saved; restart sends only missing parts; waits for `AVAILABLE`; publish call never repeated; crash or timeout in `PUBLISHING` ends `FAILED` and nothing is sent again |
| `FileSource` | Size from `Range: bytes=0-0` and from `Content-Length` when `Range` is ignored; exact byte range read; host that answers `200` to a range is read from the start and skipped; link without a size rejected; pre-signed link that refuses `HEAD` works |
| `...PostService` | Get, change and delete call the right platform call with the account's token; change sets the ID from the path; no upload row created |
| `UploadError` | Platform, network and service failures get the right `source`; no stack trace or exception text in any `detail`; `detail` cut at 500 and platform texts at 300; unknown platform fields and non-JSON replies dropped; output is valid JSON of at most 2,000 characters, even for a huge reply |
