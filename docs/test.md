# Test

**Status: built.**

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
- `api-test/run.sh <database>` starts throwaway containers, runs the suite and removes them. Run it once for each of H2, PostgreSQL and MySQL.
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

## Upload tests
**Status: design, for review.** The upload code is the core of the service, so it is tested at four levels, from the inside out.

| Level | What it proves | How |
|---|---|---|
| Unit | Each decision of the worker and the uploaders: what a step does in each status, retries, the recovery rules | JUnit with fake `...Publisher` classes and a fake clock; the cases are in the [LLD](lld.md#unit-tests) |
| Database | The claim: two threads race for one row and exactly one wins; a claimed row is skipped until its hold ends; nothing is read without the account ID | JUnit on H2, and the API suite on PostgreSQL and MySQL |
| API, one replica | Every upload case below, against the real image | Karate and a stateful mock platform |
| API, several replicas | Many replicas on one database never repeat or lose an upload, also when one is killed | `api-test/run.sh postgres --replicas 3` |

### The mock platform
One Karate mock serves fake Instagram, YouTube and LinkedIn, **keeps state** (containers, upload addresses, files received, posts made) and **counts every call**, so a test can say "publish was called exactly once". It is also the file host. Its behaviour is set per test through a control call, one fault at a time:

| Fault | What the mock does |
|---|---|
| `fail` | Answers `4xx` or `5xx` on the Nth call to a named step |
| `timeout` | Never answers that call |
| `drop` | Closes the connection after it has read the request |
| `complete-then-hold` | **Does the work** (makes the post, keeps the bytes), then holds the answer. The test kills the replica in this moment, then releases the mock. This is the "the platform did it, the server died before saving" case, made exact |
| `slow` | Answers after a set delay (a long file send) |
| File host mode | `range` (answers `206`), `no-range` (ignores `Range`, answers `200`), `get-only` (refuses `HEAD`, like a pre-signed link), `no-size` (no `Content-Length`) |

For the tests, `app.uploads.lease-seconds`, `poll-seconds` and `check-seconds` are set to a few seconds, so a crash is recovered in seconds, not minutes.

### Several replicas
`run.sh postgres --replicas 3` starts three containers of the image on one PostgreSQL (H2 cannot be shared) and one mock. The tests send each request to a different replica, and read the status from another.

| Case | Expected |
|---|---|
| 100 uploads sent at once to 3 replicas | All `PUBLISHED`; the mock saw each post exactly once |
| 1,000 uploads (a heavy day) | All `PUBLISHED`; exactly once; the time is reported |
| One replica killed (`docker kill`) in the middle of a file send | Another replica resumes from the byte the mock has; one video |
| Replica killed after `complete-then-hold` on Instagram publish | Another asks the container, sees `PUBLISHED`; no second post; upload `PUBLISHED` with empty `post_id` |
| Same, on LinkedIn publish | `FAILED` with the interrupted message; the mock saw one post, not two |
| Same, on YouTube's last piece | Another resumes the address; the mock returns the same video; one video |
| All replicas stopped with uploads waiting, then started | Every upload carries on and finishes |
| Two uploads for the same account | Run one step at a time, never two at once |
| Replica killed while holding a row | The row is taken by another after the hold ends, not before |

### Upload cases (one replica)
| Case | Expected |
|---|---|
| `POST` for each Instagram type, YouTube video and each LinkedIn type | `202` with `upload_id`; status reaches `PUBLISHED` with `post_id` and `permalink`; the mock received the caller's fields unchanged |
| Missing required field, story with both or neither of image and video, carousel with 1 or 21 items | `400`, no row saved |
| Account of another platform, not `CONNECTED`, unknown, platform disabled | `400`, `409`, `404`, `503` |
| Status of an unknown upload, or of another account's upload | `404` |
| List uploads with `status`, `platform`, `post_type`, `page`, `size` | Filtered, newest first; `size` over 200 refused |
| Instagram container `IN_PROGRESS` for a while | Status `PROCESSING`, then `PUBLISHED`; publish called once |
| Instagram container `ERROR` or `EXPIRED` | `FAILED` with the platform's error; publish never called |
| Platform `4xx` on any step | `FAILED` at once; the call was made once |
| Platform `5xx` or timeout, then success | Retried after the delays; `PUBLISHED`; the post made once |
| `5xx` on every try | `FAILED` after the sixth failure; error `NETWORK` or `PLATFORM` |
| LinkedIn publish answers `5xx` or times out | `FAILED` with the interrupted message; not retried |
| YouTube connection dropped in the middle of the file | Resumes from the byte the mock reports; the mock holds the whole file once |
| YouTube with a cover | Cover set only after the video is `succeeded` |
| LinkedIn video | Parts sent in order with their ETags; finish called once; waits for `AVAILABLE`; one post |
| LinkedIn processing fails | `FAILED`; no post |
| Each file host mode above | Size and bytes read correctly; `no-size` is `400` |
| Huge or HTML platform error | Stored error is valid JSON of at most 2,000 characters; no stack trace |
| Disconnect with an unfinished upload | `409`; after it ends, `204` and the uploads are gone |
| The same request sent twice | Two uploads, two posts |
| List Instagram posts and YouTube videos, page by page | Each page as the mock returns it; the next page token or cursor is passed on |
| Get, change and delete (YouTube, LinkedIn); get (Instagram) | Right call and token; no upload row created |

Real platforms are not used here. Before a release, one real upload per platform is done by hand (see below).

## Manual checks
These need the public HTTPS address and real developer apps.

- For each platform: **Connect**, sign in, and see the account listed.
- Cancel a sign-in and see the message on the page.
- Disable a platform and see its message and the greyed out button.
- Upload once for real on each platform (a reel, a video, a text post), and list the posts.
