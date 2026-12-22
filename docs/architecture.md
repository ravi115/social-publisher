# Architecture

## What the platform does
social-publisher is one API for publishing to YouTube, LinkedIn and Instagram, using the operator's own developer apps and accounts. Its parts, in the order they are designed and built:

| Part | Does | State |
|---|---|---|
| Platform registration | Stores each platform's developer app details, encrypted | For review |
| Sign-in and accounts | Connects accounts and keeps their tokens, with a simple page | For review |
| Uploads | Posts to Instagram (reel, image, story, carousel), YouTube (video) and LinkedIn (text, image, video, document, link, poll, reshare), and gets, changes and deletes where the platform allows | For review |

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
| `mcp` | The MCP server and its tools ([mcp](mcp.md)) | `com.socialpublisher.cloud.mcp` |
| `social-publisher-ui` (beside `social-publisher/`) | The UI: React and TypeScript, served by Caddy in its own container | none |
| `api-test` | [API tests](test.md) (Karate) against the running image; not part of the WAR | none |

`gradle build` produces `build/libs/social-publisher-<buildNo>.war`; `buildNo` is a UTC timestamp, or `-PbuildNo=42`.

## Uploads
Posting to Instagram, YouTube and LinkedIn is asynchronous and works the same way for all three. The caller gets an `upload_id` at once; the server does the rest and the caller reads the status. Get, change and delete are single calls to the platform, answered at once.

```mermaid
flowchart LR
  C[Caller] -->|1 POST upload| A[API]
  A -->|2 save row ACCEPTED| D[(upload table)]
  A -->|3 202 upload_id| C
  W[Workers on every replica] -->|4 take a due row| D
  W -->|5 one step, by the platform's uploader| P[Instagram, YouTube or LinkedIn]
  F[Caller's file link] -.->|file read in pieces, YouTube and LinkedIn| W
  W -->|6 save progress| D
  W -->|6 save IDs| T[(instagram_upload, youtube_upload, linkedin_upload)]
  C -->|GET upload| A
  A -->|read| D
  A -->|read| T
```

- **The database is the state.** Nothing about an upload lives only in memory. A replica that dies loses nothing; another one carries on from the row ([database](database.md#uploads)).
- **Generic row, platform table.** `upload` holds the request, status and schedule, the same for every platform. What a platform returns (container, upload address, file IDs, post ID) is in its own table. A new platform adds a table and an uploader; the workers do not change.
- **Steps, not waits.** An upload is a few short steps: for example create the container, check it until ready, publish; or start, send a piece of the file, send the next. After each step the row says when to look again, so nobody sleeps while a platform processes a file.
- **Workers.** Every replica runs a scheduled task that takes due rows with one conditional update (`claimed_until`). Only one replica gets a given row, and it expires by itself if the replica dies. The worker does not know the platform: it hands the row to that platform's `PlatformUploader`.
- **Files.** Instagram fetches the file from the caller's link itself. For YouTube and LinkedIn we read the link in pieces and send each piece on; nothing is stored, and a restart continues from the byte the platform has. Sending a piece again is harmless. Any host works (S3, R2, a CDN).
- **Post at most once.** Where a call makes the post, the row is marked `PUBLISHING` first. After a crash Instagram is asked about the container; YouTube resumes the same upload address, which answers with the same video; LinkedIn cannot be asked, so an upload interrupted while posting is stopped as `FAILED` and never sent again.
- **No content checks.** We never check a file's size, length, format or a caption's length; the platform refuses what it does not accept and its answer is returned as it is.
- **No duplicate checks.** The same request sent twice is two uploads: that is the caller's decision, as it is on the platform.
- **Errors.** The platform's error is stored on the row, cut to a fixed size, and returned unchanged by the status call.

### Pools and threads
- **One database pool.** All tables use the one `DataSource` (Spring Boot's HikariCP). Size: `spring.datasource.hikari.maximum-pool-size`. A step holds a connection only for its short reads and writes, never during a call to a platform.
- **One shared, sized connection pool.** Every platform call and file read goes through one Apache HttpClient 5 with one pool (default 200 connections in all, 100 per host, per replica). The pool is sized from the work, not set to 1 or 2: a step uses one connection, a file piece two (one to read the file, one to send it), and at most `app.uploads.max-concurrent` steps run, so the pool never limits them. Connections are kept alive and reused; a connection idle for 2 seconds or more is checked before it is reused. Two `RestClient`s sit on it, one for API calls (60 second timeout) and one for file bytes (20 minutes). The timeouts count time with no bytes, not the whole transfer, so a file of several GB is not cut while it is moving. The client never retries a request by itself: a retry that made a second post would be ours to decide, and only the worker does it ([LLD](lld.md#threads-and-pools)).
- **Virtual threads.** Java 25 and Spring Boot 4.2 support them, and `application.yml` already sets `spring.threads.virtual.enabled: true`. That makes Spring's own executors and schedulers virtual. Java 24 and later no longer pin a virtual thread inside `synchronized` code, so waiting on a platform call is cheap. The app runs as a WAR on Tomcat 11, so Tomcat's request threads are Tomcat's own and unchanged; they do not run uploads.
- **Limits.** Virtual threads are not limited, so the limits are ours: `app.uploads.max-concurrent` steps at once (default 50) and one running step per account. A step that moves video bytes sends at most `app.uploads.chunk-mb` (default 32), so a crash loses at most that much; a running step keeps its hold by extending it. The database pool is the other limit.
