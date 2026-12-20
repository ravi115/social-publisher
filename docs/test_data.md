# Test data

Every test and its status, so we always know what is done. Statuses: **Pass**, **Fail**, **Pending** (to write or run), **TBD** (needs a decision or something outside our control). Update this file whenever a test is added or its result changes. The cases themselves are described in [test](test.md) and the [LLD](lld.md#unit-tests).

Last full run: 2026-12-19. Unit and mock tests and the API suite on H2 passed; nothing failed.

| Pass | Fail | Pending | TBD | Total |
|---|---|---|---|---|
| 80 | 0 | 47 | 4 | 131 |


## Unit tests (JUnit)

| S. No | Test method name | Description | Status |
|---|---|---|---|
| 1 | `AuthFilterTest.wrongOrMissingKeyNeverReachesTheChain` | Wrong or missing key: 401 body, chain not called | Pass |
| 2 | `AuthFilterTest.rightKeyAndOpenPathsPass` | Right key and paths outside /api pass | Pass |
| 3 | `DomainTest.platformNamesIgnoreCaseAndUnknownOnesAreRejected` | Platform name any case; unknown rejected | Pass |
| 4 | `DomainTest.accountExpiresOnlyWhenItCannotBeRenewed` | EXPIRED only when expired with no refresh token | Pass |
| 5 | `TokenCipherTest.roundTripsAndUsesAFreshIv` | Decrypts what it encrypted; fresh IV each time | Pass |
| 6 | `TokenCipherTest.rejectsTamperedText` | Altered text fails | Pass |
| 7 | `PlatformServiceImplTest.missingKeyIsRejected` | Registration with a missing app_config key | Pass |
| 8 | `PlatformServiceImplTest.duplicateIsRejected` | Registering twice | Pass |
| 9 | `PlatformServiceImplTest.secretIsNeverReturned` | client_secret never in a response | Pass |
| 10 | `PlatformServiceImplTest.enableClearsTheMessageAndDisableSetsADefault` | Enable/disable message rules | Pass |
| 11 | `PlatformServiceImplTest.deleteIsRefusedWhileAccountsExist` | Delete platform with accounts | Pass |
| 12 | `SignInServiceImplTest.connects` | Successful sign-in saves the account | Pass |
| 13 | `SignInServiceImplTest.refusesWithoutSavingAnything` | Failed sign-in saves nothing | Pass |
| 14 | `PlatformClientTest.authorizationUrlIsEncoded` | Authorization URL built and encoded | Pass |
| 15 | `PlatformClientTest.linkedInTokenAndAccount` | LinkedIn token and account calls | Pass |
| 16 | `PlatformClientTest.instagramListsTheAssignedAccountsAndReadsJsonSentAsTextJavascript` | Instagram accounts; JSON sent as text/javascript | Pass |
| 17 | `PlatformClientTest.platformErrorBecomesPlatformCallException` | Platform error to PlatformCallException | Pass |
| 18 | `ApplicationStartsTest.appConfigIsEncryptedInTheTableAndReadsBack` | App starts; app_config encrypted in the table | Pass |

## Mock platform self-tests (JUnit)

| S. No | Test method name | Description | Status |
|---|---|---|---|
| 19 | `MockPlatformTest.signInScenariosStillWork` | Mock sign-in flows | Pass |
| 20 | `MockPlatformTest.instagramHappyPathWithContainerProgressAndOnePublish` | Instagram container progress, one publish | Pass |
| 21 | `MockPlatformTest.instagramContainerErrorAndExpiredNeverPublish` | Container ERROR/EXPIRED never publishes | Pass |
| 22 | `MockPlatformTest.instagramCarouselAndValidation` | Carousel and mock validation | Pass |
| 23 | `MockPlatformTest.instagramListsMediaPageByPage` | Instagram media paging | Pass |
| 24 | `MockPlatformTest.youtubeResumableUploadWithResumeAndCompletedAnswerRepeated` | YouTube resume; finished upload answered again | Pass |
| 25 | `MockPlatformTest.youtubeStartRefusesWhatWeMustRemove` | YouTube start refuses fields we must strip | Pass |
| 26 | `MockPlatformTest.youtubeProcessingThumbnailListUpdateDelete` | YouTube processing, cover, list, update, delete | Pass |
| 27 | `MockPlatformTest.youtubeProcessingFailedShowsReason` | YouTube processing failure reason | Pass |
| 28 | `MockPlatformTest.youtubeDropKeepsHalfThenResumes` | Dropped connection keeps half, then resumes | Pass |
| 29 | `MockPlatformTest.linkedinImagePostGetChangeDelete` | LinkedIn image post, get, change, delete | Pass |
| 30 | `MockPlatformTest.linkedinVideoPartsEtagsFinalizeProcessingAndPost` | LinkedIn video parts, ETags, finalize, post | Pass |
| 31 | `MockPlatformTest.linkedinProcessingFailed` | LinkedIn processing failure | Pass |
| 32 | `MockPlatformTest.failFaultHitsTheNthCallOnlyAndTimesRepeats` | Fault: fail on the Nth call | Pass |
| 33 | `MockPlatformTest.timeoutNeverAnswersUntilReset` | Fault: timeout | Pass |
| 34 | `MockPlatformTest.dropClosesTheConnectionAfterReadingTheRequest` | Fault: drop | Pass |
| 35 | `MockPlatformTest.completeThenHoldDoesTheWorkThenWaitsForRelease` | Fault: complete then hold | Pass |
| 36 | `MockPlatformTest.slowAnswersAfterTheDelayWithTheWorkDone` | Fault: slow | Pass |
| 37 | `MockPlatformTest.youtubeCompleteThenHoldOnTheLastPieceMakesTheVideoOnce` | YouTube last piece held: one video | Pass |
| 38 | `MockPlatformTest.fileHostModes` | File host modes | Pass |
| 39 | `MockPlatformTest.aLargeUploadIsCountedAndHashed` | Large upload counted and hashed | Pass |
| 40 | `MockPlatformTest.resetClearsEverythingAndReleasesHolds` | Reset clears state and holds | Pass |

## API tests (Karate, real image, H2)

| S. No | Test method name | Description | Status |
|---|---|---|---|
| 41 | `authorization › <method> <path> needs the right key` | Every /api endpoint without or with a wrong key: 401 (outline, 16 rows) | Pass |
| 42 | `authorization › <path> is open` | Swagger, spec and health open without a key | Pass |
| 43 | `connect › start a sign-in` | Connect returns the authorization URL | Pass |
| 44 | `platform › register <name>` | Register each platform: 201, callback_url, no secret | Pass |
| 45 | `platform › unknown platform` | Unknown platform name: 400 | Pass |
| 46 | `platform › <platform> without <key>` | Each required key left out: 400 | Pass |
| 47 | `platform › LinkedIn without the header <key>` | LinkedIn required header settings | Pass |
| 48 | `platform › life of a registration` | List, get, update, disable, enable, delete, 404s, 409 | Pass |
| 49 | `sign-in-and-accounts › connect <platform>` | Connect and return with a code, per platform | Pass |
| 50 | `sign-in-and-accounts › one Instagram sign-in with two accounts` | Two accounts from one sign-in | Pass |
| 51 | `sign-in-and-accounts › <platform> sign-in with code <code> ends in <error>` | Platform error, no account, missing permission | Pass |
| 52 | `sign-in-and-accounts › cancelled, expired and reused sign-ins` | cancelled and expired state results | Pass |
| 53 | `sign-in-and-accounts › unregistered and disabled platforms` | 404 and 503 on connect, unavailable on callback | Pass |
| 54 | `sign-in-and-accounts › a token past its expiry without a refresh token` | Account shows EXPIRED | Pass |
| 55 | `instagram/reel › a reel is posted once, with the caller's fields unchanged` | Reel: 202, PUBLISHED, one publish, fields unchanged | Pass |
| 56 | `instagram/reel › the container is still processing for a while, publish is called once` | IN_PROGRESS then PUBLISHED, one publish | Pass |
| 57 | `instagram/reel › the container ends in ERROR, publish is never called` | FAILED with platform error | Pass |
| 58 | `instagram/reel › a bad request is refused with 400 and the field named` | Missing fields, story with both/neither, carousel size, non-HTTPS link | Pass |
| 59 | `instagram/reel › an unknown account and another upload's id are 404` | 404 for unknown account or another account's upload | Pass |
| 60 | `instagram/types › an image` | Image post | Pass |
| 61 | `instagram/types › a story with a video` | Video story | Pass |
| 62 | `instagram/types › a carousel creates one container per item, then the parent, then publishes once` | Carousel flow | Pass |
| 63 | `instagram/types › list posts page by page, and get one` | Instagram list and get | Pass |
| 64 | `youtube/video › a video of <size> bytes through a <mode> host arrives whole, in pieces, as one video` | Whole, pieces and SHA-256 over range, get-only, no-range hosts | Pass |
| 65 | `youtube/video › a link that gives no size is refused, nothing is sent to YouTube` | no-size link: 400 | Pass |
| 66 | `youtube/video › the cover is set only after YouTube has processed the video` | Cover after processing | Pass |
| 67 | `youtube/video › YouTube refuses the video with a 4xx, the call is made once` | 4xx: FAILED at once, one call | Pass |
| 68 | `youtube/video › a connection dropped in the middle of the file is resumed from the byte YouTube has` | Resume after a drop; one video; SHA-256 matches | Pass |
| 69 | `youtube/video › list, get, change and delete a video` | YouTube list, get, change, delete | Pass |
| 70 | `linkedin/posts › a text post carries author and lifecycleState, nothing else added` | Text post body | Pass |
| 71 | `linkedin/posts › one image goes in content.media, no link field is sent on` | Single image | Pass |
| 72 | `linkedin/posts › several images go in content.multiImage in order` | Multi-image | Pass |
| 73 | `linkedin/posts › a document` | Document post | Pass |
| 74 | `linkedin/posts › a video in parts, with a cover and captions, waits for AVAILABLE, one post, file intact` | Video parts, ETags, cover, captions, one post, SHA-256 | Pass |
| 75 | `linkedin/posts › a video that LinkedIn cannot process is FAILED and nothing is posted` | PROCESSING_FAILED: no post | Pass |
| 76 | `linkedin/posts › an article, a poll and a reshare` | Article, poll and reshare bodies | Pass |
| 77 | `linkedin/posts › the publish call times out or fails with 5xx: never repeated, the upload says it was interrupted` | Interrupted-posting rule: one call, FAILED with the message | Pass |
| 78 | `linkedin/posts › LinkedIn refuses the post with a 4xx: FAILED with its error` | 4xx: FAILED with the platform error | Pass |
| 79 | `linkedin/posts › a bad request is refused with 400 and the field named` | LinkedIn field validation | Pass |
| 80 | `linkedin/posts › change and delete a post` | LinkedIn change and delete | Pass |

## API tests still to write (docs/test.md, one replica)

| S. No | Test method name | Description | Status |
|---|---|---|---|
| 81 | `uploads › account of another platform, not CONNECTED, platform disabled` | 400, 409, 503 (404 for unknown is done) | Pending |
| 82 | `uploads › list with status, platform, post_type, page, size` | Filters, newest first, size over 200 refused | Pending |
| 83 | `uploads › retry: 5xx or timeout, then success` | Retried after 10 s, 30 s ...; one post | Pending |
| 84 | `uploads › retry: 5xx on every try` | FAILED after the sixth failure | Pending |
| 85 | `uploads › Instagram 4xx on a step` | FAILED at once; call made once | Pending |
| 86 | `uploads › huge or HTML platform error` | Stored error is valid JSON, at most 2,000 characters, no stack trace | Pending |
| 87 | `uploads › request, upload_uri and file links never exposed` | Not in any response or log line | Pending |
| 88 | `uploads › disconnect with an unfinished upload` | 409; after it ends 204 and uploads gone | Pending |
| 89 | `uploads › the same request sent twice` | Two uploads, two posts | Pending |
| 90 | `uploads › a call whose first attempt gets a dropped connection` | Not retried by the client; the worker retries on its own delays | Pending |
| 91 | `uploads › the mock closes an idle connection, then a call is made` | Call succeeds on a new connection | Pending |
| 92 | `uploads › a 100 MB file read slowly` | Not cut; SHA-256 matches | Pending |
| 93 | `uploads › Instagram get` | Get one post by id; no upload row | Pending |
| 94 | `uploads › file on LocalStack` | Size and bytes read correctly from LocalStack S3 (needs LOCALSTACK_AUTH_TOKEN and its terms checked) | TBD |

## Multi-replica and kill tests (run.sh postgres --replicas 3)

| S. No | Test method name | Description | Status |
|---|---|---|---|
| 95 | `replicas › 100 uploads at once` | All PUBLISHED, each post seen once | Pending |
| 96 | `replicas › 1,000 uploads` | All PUBLISHED, exactly once; time reported | Pending |
| 97 | `replicas › kill during a file send` | Another replica resumes; one video; SHA-256 matches | Pending |
| 98 | `replicas › kill after Instagram publish (complete-then-hold)` | No second post; PUBLISHED with empty post_id | Pending |
| 99 | `replicas › kill after LinkedIn publish` | FAILED with the interrupted message; one post | Pending |
| 100 | `replicas › kill on YouTube's last piece` | Same video; one video | Pending |
| 101 | `replicas › all replicas stopped, then started` | Every upload carries on | Pending |
| 102 | `replicas › two uploads for one account` | One step at a time | Pending |
| 103 | `replicas › kill while holding a row` | Taken only after the hold ends | Pending |
| 104 | `replicas › a long step on one replica` | Hold extended; no other replica takes the row | Pending |

## Database variants (same API suite)

| S. No | Test method name | Description | Status |
|---|---|---|---|
| 105 | `api suite on PostgreSQL` | run.sh postgresql: the whole API suite | Pending |
| 106 | `api suite on MySQL` | run.sh mysql: the whole API suite | Pending |

## Unit tests still to write (docs/lld.md#unit-tests)

| S. No | Test method name | Description | Status |
|---|---|---|---|
| 107 | `ApiKeyAuthenticator` | Right, wrong, missing, empty key; no start without APP_API_KEY | Pending |
| 108 | `Definitions` | Keys, post types and operations per platform | Pending |
| 109 | `PlatformRepository / AccountRepository` | Encrypted tokens; same account updates one row | Pending |
| 110 | `PlatformClientFactory` | Client kept; rebuilt after updated_at changes | Pending |
| 111 | `HttpClientConfig` | Pool sizes, timeouts, no automatic retries, stale connection replaced | Pending |
| 112 | `ApiErrors` | Each exception to its status; 500 has the fixed message | Pending |
| 113 | `Log masking` | Tokens, secrets and codes never in a log line | Pending |
| 114 | `UploadServiceImpl` | Account checks; row saved ACCEPTED; get returns post_id and permalink | Pending |
| 115 | `InstagramRequestValidator / YouTubeRequestValidator / LinkedInRequestValidator` | Required fields and HTTPS rules per type | Pending |
| 116 | `UploadRepositoryImpl` | One claim winner; lease skipped; account ID always required | Pending |
| 117 | `Platform upload repositories` | Own table only; cascade delete | Pending |
| 118 | `UploadWorker` | Step per status; retry; slot limit; one step per account | Pending |
| 119 | `RetryPolicy` | 10 s, 30 s, 90 s, 4.5 min, 13.5 min, then fail | Pending |
| 120 | `InstagramUploader` | Calls, crash recovery, 4xx and 5xx | Pending |
| 121 | `YouTubeUploader` | Start, pieces, resume, cover | Pending |
| 122 | `LinkedInUploader` | Files, ETags, restart, never repeat the post call | Pending |
| 123 | `FileSource` | Size probes, byte ranges, redirects, HEAD-refusing links, no-size rejected | Pending |
| 124 | `PostService classes (get, change, delete)` | Right call and token; no upload row | Pending |
| 125 | `UploadError` | Sources, no stack trace, size limits, valid JSON | Pending |
| 126 | `UploadContexts` | Token renewed 2 minutes before expiry and saved | Pending |
| 127 | `RequestFields` | link, exactlyOne, requireText | Pending |

## Manual checks before a release

| S. No | Test method name | Description | Status |
|---|---|---|---|
| 128 | `one real upload to YouTube` | Done by hand by the owner, after QA passes (YouTube) | TBD |
| 129 | `one real upload to LinkedIn` | Done by hand by the owner, after QA passes (LinkedIn) | TBD |
| 130 | `one real upload to Instagram` | Done by hand by the owner, after QA passes (Instagram) | TBD |
| 131 | `UI against the real backend` | Uploads, Accounts, Developers pages and the phone layout looked at in a browser | Pending |

## MCP tests (docs/mcp.md, design for review)

| S. No | Test method name | Description | Status |
|---|---|---|---|
| 132 | `mcp › tools/list` | The 24 tools, each with a description, its fields and its annotations | TBD |
| 133 | `mcp › no key` | A call without `X-API-Key` is 401 | TBD |
| 134 | `mcp › one post tool per platform` | Reaches PUBLISHED on the mock | TBD |
| 135 | `mcp › errors` | An EXPIRED account and a bad field give isError true | TBD |
| 136 | `mcp › tool unit tests` | Each tool builds the same body as the REST call | TBD |
