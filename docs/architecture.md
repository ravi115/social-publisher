# Architecture

## What the platform does
social-publisher is one API for publishing to YouTube, LinkedIn and Instagram, using the operator's own developer apps and accounts. Its parts, in the order they are designed and built:

| Part | Does | State |
|---|---|---|
| Platform registration | Stores each platform's developer app details, encrypted | For review |
| Sign-in and accounts | Connects accounts and keeps their tokens, with a simple page | For review |
| Instagram operations | Posts reels, images, stories and carousels to Instagram | For review |
| YouTube and LinkedIn operations | The same for each | Not designed |

```mermaid
flowchart LR
  U[Operator] -->|HTTPS| W[social-publisher-ui]
  W -->|REST, X-API-Key| S[social-publisher]
  U -.->|REST or Swagger| S
  S --> D[(Database)]
  S -->|sign-in, later publishing| P[YouTube, LinkedIn, Instagram]
```

## How it is put together
Multi-module Gradle project (Java 25, Spring Boot 4.2), a WAR on Tomcat. Class-level detail: [LLD](lld.md).

| Module | Holds | Package |
|---|---|---|
| root (`social-publisher/`) | The application and its configuration | `com.socialpublisher.cloud` |
| `rest-base` | `social-publisher.yaml` and the code generated from it | `com.socialpublisher.cloud.rest.base` |
| `rest` | Controllers and filters | `com.socialpublisher.cloud.rest` |
| `api` | Service interfaces and domain types | `com.socialpublisher.cloud.api` |
| `impl` | Services and database layer | `com.socialpublisher.cloud.impl` |
| `mcp` | MCP definition and implementation (later) | `com.socialpublisher.cloud.mcp` |
| `social-publisher-ui` (beside `social-publisher/`) | The UI: React and TypeScript, served by Caddy in its own container | none |
| `api-test` | [API tests](test.md) (Karate) against the running image; not part of the WAR | none |

`gradle build` produces `build/libs/social-publisher-<buildNo>.war`; `buildNo` is a UTC timestamp, or `-PbuildNo=42`.

## Instagram operations
Posting is asynchronous. The caller gets an `upload_id` at once; the server does the rest and the caller reads the status.

```mermaid
flowchart LR
  C[Caller] -->|1 POST upload| A[API]
  A -->|2 save row ACCEPTED| D[(upload table)]
  A -->|3 202 upload_id| C
  W[Workers on every replica] -->|4 take a due row| D
  W -->|5 one step| I[Instagram]
  W -->|6 save progress| D
  C -->|GET upload| A
  A -->|read| D
```

- **The `upload` table is the state.** Nothing about an upload lives only in memory. A replica that dies loses nothing; another one carries on from the row ([database](database.md#instagram-operations)).
- **Steps, not waits.** An upload is a few short steps: create the container, check it until ready, publish. After each step the row says when to look again, so nobody sleeps while Instagram processes the file.
- **Workers.** Every replica runs a scheduled task that takes due rows with one conditional update (`claimed_until`). Only one replica gets a given row, and it expires by itself if the replica dies.
- **Publish at most once.** A row is marked `PUBLISHING` before the publish call. After a crash, Instagram is asked about the container first; if it is already published, nothing is sent again.
- **No duplicate checks.** The same request sent twice is two uploads: that is the caller's decision, as it is on Instagram.
- **History.** A daily job moves finished uploads older than 30 days to `upload_archive`, so the live table stays small and the dashboard still has the history.
- **Errors.** Instagram's error is stored on the row and returned unchanged by the status call.

### Pools and threads
- **One database pool.** All tables use the one `DataSource` (Spring Boot's HikariCP). Size: `spring.datasource.hikari.maximum-pool-size`. A step holds a connection only for its short reads and writes, never during a call to Instagram.
- **One HTTP client.** All platform calls use the one shared `RestClient` ([LLD](lld.md#platform-clients)). No client per request.
- **Virtual threads.** Java 25 and Spring Boot 4.2 support them, and `application.yml` already sets `spring.threads.virtual.enabled: true`. That makes Spring's own executors and schedulers virtual. Java 24 and later no longer pin a virtual thread inside `synchronized` code, so waiting on a platform call is cheap. The app runs as a WAR on Tomcat 11, so Tomcat's request threads are Tomcat's own and unchanged; they do not run uploads.
- **Limits.** Virtual threads are not limited, so the limits are ours: `app.uploads.max-concurrent` steps at once (default 50) and one running step per account. The database pool is the other limit.
