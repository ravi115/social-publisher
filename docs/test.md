# Test

**Status: built for registration, sign-in and accounts; the upload tests below are design, for review.**

| Level | Tests | Tool | Runs |
|---|---|---|---|
| API (main) | Every endpoint of the running Docker image, including [uploads and several replicas](#upload-tests) | [Karate](https://docs.karatelabs.io) 2 (`karate-junit6` 2.1.4) | `api-test/run.sh h2`, `postgres` or `mysql` |
| Unit | Classes on their own: [cases in the LLD](lld.md#unit-tests) | JUnit, Mockito, AssertJ | `gradle build` |
| Manual | Real sign-in and the page | A browser | Before a release |

**Why Karate:** tests are readable request and response files, it checks JSON shapes without Java classes, and it includes a mock server. Selenium drives browsers, so it does not test an API.

## How the API tests run
```mermaid
flowchart LR
  K[Karate tests] -->|REST| S[social-publisher<br>Docker image]
  S --> D[(H2, PostgreSQL or MySQL)]
  S -->|platform URLs set to the mock| M[Karate mock:<br>fake YouTube, LinkedIn, Instagram]
```

- The tests live in the module `social-publisher/api-test` and call the image as a client would.
- No real platform is called. The platform URLs are [configuration](lld.md#platform-clients), pointed at the mock.
- A sign-in is tested end to end: connect, take `state` and the cookie, call the callback with a test code.
- `api-test/run.sh <database>` starts throwaway containers, runs the suite in the `qa` [environment](#environments) and removes them. Run it once for each of H2, PostgreSQL and MySQL.
- Each scenario removes what it creates.

## API test cases

### Authorization
| Case | Expected |
|---|---|
| Every `/api/**` endpoint without a key | `401` with the problem body |
| Every `/api/**` endpoint with a wrong key | `401` |
| Swagger UI, spec, health, page without a key | `200` |

### Platform registration
| Case | Expected |
|---|---|
| Register each platform | `201`; `callback_url` correct; no `client_secret` |
| Name in lower or mixed case | Accepted, returned in capitals |
| Unknown platform name | `400` |
| Each required `app_config` key left out, one at a time | `400` |
| Register the same platform twice | `409` |
| Supported list before and after registering | Three platforms; `registered`, keys, `post_types`, `operations` as in [api](api.md) |
| List, get one | `200`, same object |
| Get, update or delete an unregistered platform | `404` |
| Update `app_config` | `200`; new values; `updated_at` changed |
| Disable with a message, and without one | `200`; given or default message |
| Enable again | `enabled` true; no `message` |
| Delete without accounts | `204`, then `404` |
| Delete with an account | `409` |

### Sign-in
| Case | Expected |
|---|---|
| Connect, for each platform | `200`; authorization URL has the client ID, `state` and callback URL; cookie set |
| Connect an unregistered platform | `404` |
| Connect a disabled platform | `503` with its message |
| Successful callback | `302 ?connected=...`; account listed |
| Same account signs in again | One account, updated |
| Instagram sign-in with two assigned accounts | Two accounts |
| Instagram sign-in with no assigned account | `?error=platform`; nothing saved |
| User cancelled | `?error=cancelled` |
| Unknown, reused or missing `state`; cookie missing or different | `?error=expired` |
| A required permission not granted | `?error=permissions`; nothing saved |
| Mock returns an error | `?error=platform`; nothing saved |
| Platform disabled between connect and callback | `?error=unavailable` |

### Accounts
| Case | Expected |
|---|---|
| List all, and by platform | `200`; no tokens in the response |
| Get one | `200` |
| Token past its expiry, no refresh token | `status` `EXPIRED` |
| Disconnect | `204`, then `404` |

## Environments
The same image is run in two environments, chosen by the Spring profile ([LLD](lld.md#environments-and-configuration)). **Every test runs in `qa`. Nothing runs in `prod` until the QA suite is green.**

| | `qa` | `prod` |
|---|---|---|
| Purpose | Tests, including crashes and several replicas | Real use |
| Database | Its own, never the production one: a throwaway database on the PostgreSQL or MySQL container below, or in-memory H2 | `DB_URL`, or the H2 file in `/data` |
| Platforms | The Karate mock | YouTube, LinkedIn, Instagram |
| Files | LocalStack S3 and the mock's file host | The caller's real links |
| Timers | A few seconds | Defaults |
| Keys | Throwaway test keys | The owner's |

### Where the containers run
Docker Desktop shows containers in groups, so everything is grouped the same way: **resources in the existing `local-ai-stack` group, our services in a group named `social-publisher`**. A container joins a group by the label `com.docker.compose.project=<group>`; we set it with `docker run --label`, not with Compose.

| Group | Container | What | Used by |
|---|---|---|---|
| `local-ai-stack` | `local-postgres` (exists) | PostgreSQL 17. QA creates a database `sp_qa` per run and drops it after; no other database is touched | QA |
| `local-ai-stack` | `local-mysql` (to add) | MySQL 8, database `sp_qa` the same way | QA |
| `local-ai-stack` | `local-localstack` (to add) | S3 for the test files | QA |
| `local-ai-stack` | `local-redis` (exists) | Not used by social-publisher | none |
| `social-publisher` | `social-publisher`, `social-publisher-ui` | The running service and UI (`prod`) | production use |
| `social-publisher` | `sp-qa-1` to `sp-qa-3` | The QA replicas of the image | QA |

All of them are on the network `local-ai-stack_default`, so the QA replicas reach the databases and LocalStack by container name. The existing `social-publisher` and `social-publisher-ui` containers have no group yet; a label can only be set when a container is created, so they get it the next time they are created ([docker](docker.md)). The database credentials are those of the stack and are read from the environment by `run.sh`; they are never written in the repository.

### LocalStack (the file host)
Our service reads the caller's file from a link, so a test needs a link that behaves like S3. LocalStack gives the real S3 behaviour: `Range` answered with `206`, `Content-Range`, and **a pre-signed link that is valid for `GET` only** (so a `HEAD` is refused, as on real S3 and R2).

- **Setup:** `run.sh` starts `local-localstack` if it is not running, makes the bucket `sp-test-files`, uploads the test files, and creates their links. S3 is the only service used.
- **Signature checking is turned on** (`S3_SKIP_SIGNATURE_VALIDATION=0`). By default LocalStack skips it, and then a wrong link would pass.
- **Links are signed for `local-localstack:4566`**, the name the QA replicas use, not for `localhost`. The signature covers the host, so a link made for `localhost` would be refused when the replica uses it. Signing needs no network, so the test runner can do it.
- **Test files:** a 1 KB file, a 5 MB image, a 40 MB file (two pieces of 32 MB), a 100 MB file (a document in one request, a video in many parts). Their SHA-256 is written down when they are made; the mock compares it with what it received, so a piece that is missing, doubled or out of order is caught.
- **A real large file:** `BIG_FILE=<path>` streams that file to the bucket as the test file `big` (size and SHA-256 written down) and removes it after the run.
- **The licence:** the test image is pinned to `localstack/localstack:4.14.0`, the last one that starts without an account or token; newer images need an auth token.
- Odd hosts (answers `200` to a range, no size) cannot be made with real S3, so the mock serves those ([below](#the-mock-platform)).

### How a QA run goes
`api-test/run.sh [h2|postgres|mysql] [--replicas N]` (default `h2`, one replica):

1. Start the resources that are not running (`local-postgres`, `local-mysql`, `local-localstack`), each in `local-ai-stack`.
2. Create a fresh database `sp_qa` (not for `h2`).
3. Start `sp-qa-1` to `sp-qa-N` from `social-publisher:local`, group `social-publisher`, profile `qa`, throwaway keys, platform URLs of the mock.
4. Wait for `/actuator/health` on every replica.
5. Start the mock, make the test files and links, run the Karate suite.
6. Remove the `sp-qa-*` containers and drop `sp_qa`. The shared resources stay running.

`CHUNK_MB` and `TRANSFER_TIMEOUT_SECONDS` set the replicas' `chunk-mb` and `transfer-timeout-seconds` (to send big files fast and time out a hung piece in a minute).

`RUN_ID=<name>` lets runs go in parallel: containers `sp-qa-<name>-N`, database `sp_qa_<name>`, test files under `<name>/` in the bucket; give each its own `MOCK_PORT` and `FIRST_PORT`.

It must pass on H2, PostgreSQL and MySQL, and on three replicas on PostgreSQL.

### From QA to production
1. Build the image once: `social-publisher:<buildNo>`.
2. Run the whole QA suite on **that image** on H2, PostgreSQL, MySQL and three replicas.
3. Only if every run is green, tag **that same image** as the release (`latest`). It is not rebuilt.
4. Production starts the release image with `SPRING_PROFILES_ACTIVE=prod` (the default) and its own `DB_URL`, keys and platform apps.
5. Do the [manual checks](#manual-checks) with the real platforms.

What was tested is what runs: only the profile and the environment variables differ. Nothing is pushed to Docker Hub or published to a real platform without the owner's go-ahead.

## Upload tests
**Status: design, for review.** The upload code is the core of the service, so it is tested at four levels, from the inside out.

| Level | What it proves | How |
|---|---|---|
| Unit | Each decision of the worker and the uploaders: what a step does in each status, retries, the recovery rules | JUnit with fake `...Publisher` classes and a fake clock; the cases are in the [LLD](lld.md#unit-tests) |
| Database | The claim: two threads race for one row and exactly one wins; a claimed row is skipped until its hold ends; nothing is read without the account ID | JUnit on H2, and the API suite on PostgreSQL and MySQL |
| API, one replica | Every upload case below, against the real image | Karate, the mock and LocalStack |
| API, several replicas | Many replicas on one database never repeat or lose an upload, also when one is killed | `api-test/run.sh postgres --replicas 3` |

### The mock platform
**Where it runs:** not in a container. It is a small Java server built on Karate's HTTP server, started by the test run on the host (port 9099), in the same process as the tests. The QA replicas reach it as `host.docker.internal:9099`. It is test code only and is not part of the image. Running in the same process is what lets a test set a fault, read the call log, or release a held answer directly.

One Karate mock serves fake Instagram, YouTube and LinkedIn. It **keeps state** (containers, upload addresses, bytes received, posts made), **counts every call**, and offers `GET /mock/calls` (the call log) and `POST /mock/reset`, so a test can say "publish was called exactly once". It speaks only the calls in [knowledgebase/curl](../knowledgebase/curl/):

| Platform | The mock implements |
|---|---|
| Instagram | Create container, container status, publish, media, list media, quota |
| YouTube | Start resumable upload, send and resume (`308`, `Range`, `201`), thumbnails, videos get, list, update, delete, channels |
| LinkedIn | Initialize upload (image, document, video), part upload with ETag, finalize, video status, create post (`x-restli-id`), get, change, delete |

Its behaviour is set per test through `POST /mock/faults`, one fault at a time, naming the call and which time it happens (the Nth):

| Fault | What the mock does |
|---|---|
| `fail` | Answers `4xx` or `5xx` |
| `timeout` | Never answers that call |
| `drop` | Closes the connection after it has read the request |
| `complete-then-hold` | **Does the work** (makes the post, keeps the bytes), then holds the answer until `POST /mock/release`. The test kills the replica in this moment, then releases the mock. This is the "the platform did it, the server died before saving" case, made exact |
| `slow` | Answers after a set delay (a long file send) |
| `container` | Instagram container reports `IN_PROGRESS` N times, then `FINISHED`, `ERROR` or `EXPIRED` |
| `processing` | YouTube or LinkedIn video reports processing N times, then done or failed |
| `fetch` | The Instagram container reads its `video_url` as Instagram does (size and SHA-256 recorded); `ERROR` over `maxBytes` or when the read breaks at `cutAt` |

The mock also serves files at `/files/...` in four modes for the cases LocalStack cannot make: `range` (answers `206`), `no-range` (ignores `Range`, answers `200`), `get-only` (refuses `HEAD`), `no-size` (no `Content-Length`).

### Several replicas
`run.sh postgres --replicas 3` starts three replicas on one PostgreSQL (H2 cannot be shared) and one mock. The tests send each request to a different replica, and read the status from another.

- The cases are in `features/replicas` (tag `@replicas`) and run only when named: `FEATURES=classpath:features/replicas run.sh postgres --replicas 3`.
- To know which replica holds a row, the other two are frozen (`docker pause`) while it takes it; it is then killed (`docker kill`) and the others let go.
- The mock logs when each call starts and ends, so two steps of one account at once would show as overlapping calls.
- Timings go to `api-test/build/replicas-report.txt`.

| Case | Expected |
|---|---|
| 100 uploads sent at once to 3 replicas | All `PUBLISHED`; the mock saw each post exactly once |
| 1,000 uploads (a heavy day) | All `PUBLISHED`; exactly once; the time is reported |
| One replica killed (`docker kill`) in the middle of a file send | Another resumes from the byte the mock has; one video; the file's SHA-256 matches |
| Replica killed after `complete-then-hold` on Instagram publish | Another asks the container, sees `PUBLISHED`; no second post; upload `PUBLISHED` with empty `post_id` |
| Same, on LinkedIn publish | `FAILED` with the interrupted message; the mock saw one post, not two |
| Same, on YouTube's last piece | Another resumes the address; the mock returns the same video; one video |
| All replicas stopped with uploads waiting, then started | Every upload carries on and finishes |
| Two uploads for the same account | Run one step at a time, never two at once |
| Replica killed while holding a row | The row is taken by another after the hold ends, not before |
| A long step (a 100 MB document in one request) on one replica | The hold is extended; no other replica takes the row |

### Upload cases (one replica)
| Case | Expected |
|---|---|
| `POST` for each Instagram type, YouTube video and each LinkedIn type | `202` with `upload_id`; status reaches `PUBLISHED` with `post_id` and `permalink`; the mock received the caller's fields unchanged, plus only what [the LLD](lld.md#what-each-call-sends) says we add |
| Missing required field, story with both or neither of image and video, carousel with 1 or 21 items, a link that is not HTTPS | `400` naming the field, no row saved |
| Account of another platform, not `CONNECTED`, unknown, platform disabled | `400`, `409`, `404`, `503` |
| Status of an unknown upload, or of another account's upload | `404` |
| List uploads with `status`, `platform`, `post_type`, `page`, `size` | Filtered, newest first; `size` over 200 refused |
| Instagram container `IN_PROGRESS` for a while | Status `PROCESSING`, then `PUBLISHED`; publish called once |
| Instagram container `ERROR` or `EXPIRED` | `FAILED` with the platform's error; publish never called |
| Platform `4xx` on any step | `FAILED` at once; the call was made once |
| Platform `5xx` or timeout, then success | Retried after the delays; `PUBLISHED`; the post made once |
| `5xx` on every try | `FAILED` after the sixth failure; error `NETWORK` or `PLATFORM` |
| LinkedIn publish answers `5xx` or times out | `FAILED` with the interrupted message; not retried |
| YouTube connection dropped in the middle of the file | Resumes from the byte the mock reports; the file's SHA-256 matches |
| YouTube with a cover | Cover set only after the video is `succeeded` |
| LinkedIn video | Parts sent in order with their ETags; finish called once; waits for `AVAILABLE`; one post; the file's SHA-256 matches |
| LinkedIn processing fails | `FAILED`; no post |
| File on LocalStack, and each mock file mode | Size and bytes read correctly; a `HEAD`-refusing link works; `no-size` is `400` |
| Huge or HTML platform error | Stored error is valid JSON of at most 2,000 characters; no stack trace |
| Status and list never show `request`, `upload_uri` or a file link | Not present in any response or log line |
| Disconnect with an unfinished upload | `409`; after it ends, `204` and the uploads are gone |
| The same request sent twice | Two uploads, two posts |
| List Instagram posts and YouTube videos, page by page | Each page as the mock returns it; the next cursor or page token is passed on |
| A platform call whose first attempt gets a dropped connection | Not retried by the client; the worker retries it on its own delays |
| The mock closes an idle connection, then a call is made | The call succeeds on a new connection |
| A 100 MB file read slowly (the mock pauses between chunks, under the timeout) | Not cut; SHA-256 matches |
| Get, change and delete (YouTube, LinkedIn); get (Instagram) | Right call and token; no upload row created |

### Very large files
`INSTAGRAM_MAX_MB` raises the reel limit the mock enforces (default 300, so a bigger file is the over-limit case); Instagram reads the link itself, so only the mock and the docs know the limit.
`FEATURES=classpath:features/big BIG_FILE=<file> CHUNK_MB=32 TRANSFER_TIMEOUT_SECONDS=60 api-test/run.sh postgres`; without `BIG_FILE` these cases are skipped.

On 2026-12-20 a 2.6 GB file passed all 18 cases in 20.5 minutes at about 30 MB/s: one step per `poll-seconds` (1 s in `qa`) sets the speed, not the network.

| Case | Expected |
|---|---|
| YouTube, LinkedIn: the whole file | `PUBLISHED`; the mock's SHA-256 and size match; one piece of `chunk-mb` per step (YouTube), every part in order with its ETag and one finish (LinkedIn); the mock's byte count rises while the status is `PROCESSING` |
| A `5xx`, a dropped connection, or a hung answer on a piece in the middle | Retried; resumed from the byte YouTube reports (from the first part not saved on LinkedIn); one session, one video or post; SHA-256 matches |
| A `4xx` on a piece in the middle | `FAILED` at once with the platform's message; nothing more sent |
| YouTube's "how many bytes" question hangs | Times out after the API timeout, not the file timeout, then resumes |
| LinkedIn `POST /rest/posts` fails after the file | `FAILED` with the interrupted message; the post call made once |
| Instagram reel under its 300 MB limit, and each fault while Instagram reads the link | `PUBLISHED`, the mock read every byte, one post; a `4xx` fails at once; a broken read is `FAILED` with Instagram's message |
| Instagram reel over 300 MB | `FAILED` with Instagram's message; nothing published |

Real platforms are not used here. Before a release, one real upload per platform is done by hand (see below).

### Where this stands, and the order to build it
For the next session: nothing below exists yet except the first two lines of the table in "How the API tests run" (`run.sh` on H2, PostgreSQL, MySQL, the mock for sign-in).

1. The `qa` profile and `application-qa.yml` ([LLD](lld.md#environments-and-configuration)).
2. `run.sh`: groups, `--replicas`, the QA database, LocalStack, the test files and links.
3. The mock: Instagram, YouTube and LinkedIn upload calls, state, call log, faults, file modes.
4. The Karate features per area, in `features/upload`, `instagram`, `youtube`, `linkedin`.
5. The replica and kill cases (`docker kill` from the test, then `POST /mock/release`).
6. The unit and database tests with the code, class by class.

## Manual checks
These need the public HTTPS address and real developer apps.

- For each platform: **Connect**, sign in, and see the account listed.
- Cancel a sign-in and see the message on the page.
- Disable a platform and see its message and the greyed out button.
- Upload once for real on each platform (a reel, a video, a text post), and list the posts.
