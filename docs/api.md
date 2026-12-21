# API

**Status: built.** Base URL: `https://<your domain>/social-publisher`. Every call needs `X-API-Key`. The same contract is in `rest-base/src/main/resources/social-publisher.yaml` (Swagger).

This is the only way to set client IDs and secrets. Responses never contain `client_secret`.

| Method | Path | Does |
|---|---|---|
| POST | `/api/platforms` | Register a platform |
| GET | `/api/platforms` | List registered platforms |
| GET | `/api/platforms/supported` | List every platform the app supports, and what each can do |
| GET | `/api/platforms/{platform}` | Get a registered platform |
| PUT | `/api/platforms/{platform}` | Replace its `app_config` |
| PUT | `/api/platforms/{platform}/status` | Disable or enable it |
| DELETE | `/api/platforms/{platform}` | Delete the registration |

**Platform names are accepted in any case** (`youtube`, `YouTube`, `YOUTUBE`). They are stored and returned in capitals: `YOUTUBE`, `LINKEDIN`, `INSTAGRAM`.

## Platform registration

### Register
```http
POST /api/platforms
X-API-Key: <key>
Content-Type: application/json
```
**Request** (`app_config` keys per platform: [database](database.md#app_config))
```json
{
  "platform": "LINKEDIN",
  "app_config": {
    "client_id": "...",
    "client_secret": "...",
    "scope": "openid profile w_member_social",
    "Linkedin-Version": "202611",
    "X-Restli-Protocol-Version": "2.0.0"
  }
}
```
**Response** `201`
```json
{
  "id": "3f2b8c1e-5d4a-4e7f-9a10-2b6c8d0e1f23",
  "platform": "LINKEDIN",
  "callback_url": "https://<your domain>/social-publisher/callback/linkedin",
  "enabled": true,
  "app_config": {
    "client_id": "...",
    "scope": "openid profile w_member_social",
    "Linkedin-Version": "202611",
    "X-Restli-Protocol-Version": "2.0.0"
  },
  "created_at": "2026-12-15T18:00:00Z",
  "updated_at": "2026-12-15T18:00:00Z"
}
```
`callback_url` is what you register in the platform's developer portal.

### List
```http
GET /api/platforms
X-API-Key: <key>
```
**Response** `200`: an array of the object above.

### List supported platforms
```http
GET /api/platforms/supported
X-API-Key: <key>
```
**Response** `200`
```json
[
  { "platform": "YOUTUBE", "registered": false,
    "app_config": { "client_id": "", "client_secret": "", "scope": "" },
    "post_types": ["VIDEO"], "operations": ["PUBLISH", "GET", "LIST", "CHANGE", "DELETE"] },
  { "platform": "LINKEDIN", "registered": true,
    "app_config": { "client_id": "", "client_secret": "", "scope": "", "Linkedin-Version": "", "X-Restli-Protocol-Version": "" },
    "post_types": ["TEXT", "IMAGE", "VIDEO", "DOCUMENT", "ARTICLE", "POLL", "RESHARE"], "operations": ["PUBLISH", "GET", "CHANGE", "DELETE"] },
  { "platform": "INSTAGRAM", "registered": false,
    "app_config": { "client_id": "", "client_secret": "", "config_id": "", "api_version": "" },
    "post_types": ["IMAGE", "REEL", "CAROUSEL", "STORY"], "operations": ["PUBLISH", "GET", "LIST"] }
]
```
| Field | Meaning |
|---|---|
| `registered` | Whether this installation has stored app credentials for the platform |
| `app_config` | The keys to send when registering, with empty values |
| `post_types` | What can be posted: `TEXT`, `IMAGE`, `CAROUSEL` (several items in one post), `VIDEO`, `REEL`, `STORY`, `DOCUMENT`, `ARTICLE`, `POLL`, `RESHARE` |
| `operations` | What we can do with a post on that platform: `PUBLISH`, `GET`, `LIST`, `CHANGE`, `DELETE` |

`post_types` and `operations` come from the code: each platform's definition lists what it offers. You do not register them, and they are not stored in the database. Posting is described under [Platform operations](#platform-operations).

Once a platform is registered, its entry also has `enabled` and, when disabled, `message`.

### Get one
```http
GET /api/platforms/LINKEDIN
X-API-Key: <key>
```
**Response** `200`: the same object as Register returns. `404` if that platform is not registered. The platform name is accepted in any case, here and in the calls below.

### Update
```http
PUT /api/platforms/{platform}
X-API-Key: <key>
Content-Type: application/json
```
**Request:** the whole `app_config`, including `client_secret`.
```json
{ "app_config": { "client_id": "...", "client_secret": "...", "scope": "https://www.googleapis.com/auth/youtube.force-ssl" } }
```
**Response** `200`: the updated object.

### Disable or enable
For a platform that is temporarily not working. The registration and accounts are kept.
```http
PUT /api/platforms/{platform}/status
X-API-Key: <key>
Content-Type: application/json
```
**Request**
```json
{ "enabled": false, "message": "LinkedIn is down. We are working on it." }
```
`message` is optional, up to 255 characters. Without it: `<PLATFORM> is currently unavailable. We are working on it.`
**Response** `200`: the updated object, with `enabled` and `message`. Sending `{ "enabled": true }` turns it back on and clears the message.

While a platform is disabled:

| Action | Result |
|---|---|
| Start a sign-in | `503` with the message |
| Return from a sign-in already in progress | Redirect to `?error=unavailable` |
| Page | Shows the message; **Connect** is greyed out |
| List, get and disconnect accounts; get, update and delete the registration | Work as usual |
| Posting (later part) | `503` with the message |

It is a manual switch: the app does not detect outages by itself.

### Delete
```http
DELETE /api/platforms/{platform}
X-API-Key: <key>
```
**Response** `204`

### Errors
| Status | When |
|---|---|
| `400` | Unknown platform name, or a required `app_config` key is missing |
| `401` | Missing or wrong `X-API-Key` |
| `404` | That platform is not registered |
| `409` | That platform is already registered; or deleting one that has accounts |
| `500` | Any unexpected error, on every endpoint |
| `503` | The platform is disabled; `detail` is its message |

**`401`** is returned by a filter before the request reaches any controller:
```json
{ "title": "Unauthorized", "status": 401, "detail": "Missing or wrong X-API-Key" }
```

**Every `500` has the same body.** The cause and stack trace go to the log only.
```json
{ "title": "Internal Server Error", "status": 500,
  "detail": "Something went wrong. Please contact social publisher at social-publisher@gmail.com" }
```

## Sign-in and accounts

| Method | Path | API key | Does |
|---|---|---|---|
| POST | `/api/platforms/{platform}/connect` | yes | Start a sign-in |
| GET | `/callback/{platform}` | no | The platform returns the user here |
| GET | `/api/accounts` | yes | List connected accounts |
| GET | `/api/accounts/{id}` | yes | Get one account |
| DELETE | `/api/accounts/{id}` | yes | Disconnect |

### Start a sign-in
```http
POST /api/platforms/INSTAGRAM/connect
X-API-Key: <key>
```
**Response** `200`
```http
Set-Cookie: oauth_state=<state>; HttpOnly; Secure; SameSite=Lax
```
```json
{ "authorization_url": "https://www.facebook.com/dialog/oauth?client_id=...&config_id=...&state=..." }
```
The page then sends the browser to `authorization_url`. `404` if the platform is not registered.

### Callback
```http
GET /callback/instagram?code=<code>&state=<state>
```
**Response** `302` back to the UI (`APP_UI_URL`), with `platform=<NAME>` added to the query:

| Result | Location |
|---|---|
| Connected | `/?connected=INSTAGRAM` |
| User cancelled | `/?error=cancelled` |
| Unknown, expired or reused `state`, or cookie does not match | `/?error=expired` |
| A needed permission was not granted | `/?error=permissions` |
| The platform rejected the sign-in | `/?error=platform` |
| Unexpected error (the page shows the `500` message) | `/?error=server` |
| The platform is disabled (the page shows its message) | `/?error=unavailable` |

### List accounts
```http
GET /api/accounts?platform=INSTAGRAM
X-API-Key: <key>
```
`platform` is optional. **Response** `200`
```json
[
  {
    "id": "9b1c2d3e-4f50-4a61-8b72-93a4b5c6d7e8",
    "platform": "INSTAGRAM",
    "external_id": "17841400000000000",
    "username": "example.account",
    "display_name": "Example",
    "picture_url": "https://...",
    "scopes": ["instagram_basic", "instagram_content_publish"],
    "token_issued_at": "2026-12-15T18:00:00Z",
    "expires_at": null,
    "status": "CONNECTED",
    "created_at": "2026-12-15T18:00:00Z",
    "updated_at": "2026-12-15T18:00:00Z"
  }
]
```
`status`: `CONNECTED`, or `EXPIRED` when the token has expired and there is no refresh token. Tokens are never returned.

### Get one account
```http
GET /api/accounts/{id}
X-API-Key: <key>
```
**Response** `200`: one object as above. `404` if unknown.

### Disconnect
```http
DELETE /api/accounts/{id}
X-API-Key: <key>
```
**Response** `204`. Deletes our stored tokens, details and the account's uploads. `409` while an upload is still running. To withdraw access at the platform too, the user removes the app in that platform's settings.

## The UI
A separate container ([Docker](docker.md)) serves the UI at `/` and passes `/social-publisher/*` to the API, so both have one address. It asks for the API key and keeps it in the browser tab.

| Part | Does |
|---|---|
| Connect apps | A card per platform with **Connect** (greyed out, with the message, if disabled); connected accounts with **Disconnect** |
| Admin | Register, change, disable, enable and delete a platform; shows its callback URL |

---

# Platform operations

**Status: design, for review.** Each platform has its **own** API under `/api/accounts/{id}/<platform>/...`. We do not build one common post format: Instagram, YouTube and LinkedIn take different fields and have different limits. We are a thin proxy:

- The request body is the **platform's own fields, unchanged**. The only fields we add are the links to files (`video_url`, `image_url`, ...), because the caller cannot send us a file. Any option the platform supports works without a code change.
- We check only what we need to call the platform: the account exists, belongs to this platform and is `CONNECTED`, the platform is enabled, and the fields that name the files are present.
- Everything else (file size, shape, text length, quota, permissions) is decided by the platform. Its error is returned as it is, so the caller sees what to fix.
- We do not host files. The caller sends public HTTPS links. For Instagram the platform fetches the file itself. For YouTube and LinkedIn **we** read the file from the link and pass it on without storing it, so the link must answer a plain `GET` and give the file's size. Any host works: S3, Cloudflare R2, a CDN, your own server ([file links](#file-links) can sign one for you). A host that also supports `Range` makes a resumed upload faster.
- We do not check for duplicates. The same request sent twice is two posts, as on the platform itself.

| Platform | Upload | Get | Change | Delete |
|---|---|---|---|---|
| Instagram | reel, image, story, carousel | list, get | no (not allowed by Instagram) | no (not allowed with this login) |
| YouTube | video or Short | list, get | yes | yes |
| LinkedIn | text, images, video, document, article, poll, reshare | get (not confirmed, see below); no list | text only | yes |

**Swagger.** Every call is listed under its own tag in Swagger UI, so each platform and the uploads are separate groups:

| Tag | Holds |
|---|---|
| Platform | Register, change, disable, enable, delete and list platforms |
| Login | Start a sign-in |
| Account | List, get and disconnect accounts |
| Upload | Status and list of uploads, for every platform |
| Instagram | Reel, image, story and carousel uploads; list and get posts |
| YouTube | Video upload; list, get, change, delete videos |
| LinkedIn | The seven post types; get, change, delete posts |

The tags are set in `social-publisher.yaml`; the platform tags use the platform's name so a caller finds all its calls in one place.

## Uploads
An upload is a post that needs files or several calls. Every upload, on every platform, works the same way:

1. The caller sends the platform's fields. We save them and return `202` with an `upload_id` at once.
2. The server does the rest in the background and keeps the progress in the database ([architecture](architecture.md#uploads)). A server restart does not lose it.
3. The caller reads the status with the `upload_id` until it is `PUBLISHED` or `FAILED`.

Get, change and delete are single calls to the platform. They are answered at once and do not create an upload.

| Method | Path | Does |
|---|---|---|
| GET | `/api/accounts/{id}/uploads/{upload_id}` | Status of an upload |
| GET | `/api/accounts/{id}/uploads` | List the account's uploads, newest first |

```http
GET /api/accounts/{id}/uploads/{upload_id}
X-API-Key: <key>
```
**Response** `200`
```json
{
  "upload_id": "5d0c6a2e-8f3b-4c19-9a47-1e2f3a4b5c6d",
  "platform": "INSTAGRAM",
  "post_type": "REEL",
  "status": "PUBLISHED",
  "post_id": "18653741212011693",
  "permalink": "https://www.instagram.com/reel/DhHO196xgYV/",
  "error": null,
  "created_at": "2026-12-19T02:14:00Z",
  "updated_at": "2026-12-19T02:16:23Z"
}
```
`post_id` is the platform's own ID: the Instagram media ID, the YouTube video ID, the LinkedIn post URN. Use it in the get, change and delete calls of that platform.

| `post_type` | |
|---|---|
| Instagram | `REEL`, `IMAGE`, `STORY`, `CAROUSEL` |
| YouTube | `VIDEO` |
| LinkedIn | `TEXT`, `IMAGE`, `VIDEO`, `DOCUMENT`, `ARTICLE`, `POLL`, `RESHARE` |

| `status` | Meaning |
|---|---|
| `ACCEPTED` | Saved; nothing has been sent to the platform yet, or has just been |
| `PROCESSING` | The file is being sent to the platform, or the platform is processing it |
| `PUBLISHING` | Being published now (Instagram and LinkedIn; YouTube does not use it) |
| `PUBLISHED` | Done; `post_id` and `permalink` are set |
| `FAILED` | Stopped; `error` says why |

In one rare case an Instagram upload is `PUBLISHED` with an empty `post_id`: the server stopped just as Instagram published. Instagram confirms the post exists but gives no ID for it. The post is in the list call.

`404` if the upload does not exist for that account.

### List uploads
```http
GET /api/accounts/{id}/uploads?status=FAILED&page=0&size=50
X-API-Key: <key>
```
`status`, `platform` and `post_type` are optional filters; `size` is at most 200. **Response** `200`
```json
{ "items": [ { "upload_id": "...", "platform": "YOUTUBE", "post_type": "VIDEO", "status": "PUBLISHED", "permalink": "...", "created_at": "..." } ], "page": 0, "size": 50, "total": 1 }
```
Each item has the fields of the status call. 

### Failures
The platform's own error is kept and returned unchanged, so the caller knows what to do:
```json
{
  "status": "FAILED",
  "error": {
    "source": "PLATFORM",
    "status": 400,
    "detail": "Only photos or videos can be uploaded",
    "platform_error": { "message": "...", "type": "OAuthException", "code": 9004, "error_subcode": 2207052 }
  }
}
```
`source` says who failed: `PLATFORM` (it refused), `NETWORK` (it did not answer) or `SERVICE` (our own failure). `detail` is the platform's own user-facing message for `PLATFORM`, and one short sentence for the others; a stack trace is never returned or stored. `platform_error` has the platform's main error fields. The whole error is at most 2,000 characters ([rules](database.md#error-rules)).

**What is retried.** A timeout or a platform `5xx` is tried again, up to 5 times, a little later each time (not the call that makes a LinkedIn post: it may already exist, so that upload ends as `FAILED` and is not sent again). A platform `4xx` (a bad file, a limit, a missing permission) is not: the upload is `FAILED` at once. An upload also fails when the platform says it has expired (Instagram drops an unpublished container after 24 hours). We set no time limit of our own: expiry is the platform's.

**After a restart.** Each replica picks up unfinished uploads from the database and continues where they stopped. A file send continues from the byte the platform has. A post is never made twice: before publishing again we ask the platform, and where the platform cannot be asked (LinkedIn) the upload is `FAILED` with a message that it may or may not have been posted, and it is not sent again ([LLD](lld.md#a-crash-while-posting)).

**Errors of every upload call**

| Status | When |
|---|---|
| `400` | A field we check is missing or wrong; the account is not on this platform |
| `401` | Missing or wrong `X-API-Key` |
| `404` | Unknown account |
| `409` | The account is not `CONNECTED` (expired or revoked); the user has to connect again |
| `503` | The platform is disabled by the admin; `detail` is its message |

Errors that happen while an upload runs are not returned by the `POST`; they appear on the status ([Failures](#failures)). The get, change and delete calls also return `502` when the platform did not answer, and a refusal comes back with the platform's own status and message.

**Response of every upload call** `202`
```json
{ "upload_id": "5d0c6a2e-8f3b-4c19-9a47-1e2f3a4b5c6d", "status": "ACCEPTED" }
```

## File links
**Optional.** Gives the caller links to put a file on the owner's own S3 or Cloudflare R2 bucket, and a link a platform can read it from. A storage type is on when its `APP_STORAGE_<TYPE>_*` variables are set ([docker](docker.md)); with none set the calls answer `503`.

```http
POST /api/files/upload-requests
{ "storage_type": "R2", "file_name": "reel.mp4", "content_type": "video/mp4", "size": 2612603800 }
```
| Field | Meaning |
|---|---|
| `storage_type` | `S3` or `R2`: which configured bucket gets the file. Optional when only one is configured; a type that is not configured is `400` and the answer lists the ones that are |
| `file_name` | Required; kept in the key |
| `content_type` | Optional; returned as the header the upload must carry |
| `size` | Required, in bytes; decides single or multipart |
| `expires_minutes` | How long `file_url` works; default 1440, at most 10080 |

**Up to 100 MB: one `PUT`.**
```json
{ "storage_type": "R2", "key": "uploads/3f2a.../reel.mp4", "upload_url": "https://...", "upload_headers": { "Content-Type": "video/mp4" },
  "upload_expires_at": "2026-12-21T11:15:00Z", "file_url": "https://...", "file_expires_at": "2026-12-22T09:15:00Z" }
```
`PUT` the bytes to `upload_url` with `upload_headers`; then send `file_url` as `video_url`, `image_url` and so on. Nothing more to call.

**Over 100 MB: multipart.** The answer has `multipart` instead of `upload_url`:
```json
{ "storage_type": "R2", "key": "uploads/3f2a.../reel.mp4", "file_url": "https://...", "file_expires_at": "2026-12-22T09:15:00Z",
  "multipart": { "upload_id": "...", "part_size": 104857600, "upload_expires_at": "2026-12-21T11:15:00Z",
                 "parts": [ { "part_number": 1, "url": "https://..." }, { "part_number": 2, "url": "https://..." } ] } }
```
`PUT` part *n* (exactly `part_size` bytes; the last is the rest) to its `url` and keep the `ETag` header of each answer; parts may go in parallel and a failed part is sent again alone. Then finish:
```http
POST /api/files/upload-requests/complete
{ "storage_type": "R2", "key": "uploads/3f2a.../reel.mp4", "upload_id": "...", "parts": [ { "part_number": 1, "etag": "\"9b2c...\"" } ] }
```
**Response** `200` `{ "key": "...", "size": 2612603800 }`; `file_url` works from then on. A file is not readable before it is completed.

- **Why multipart and not one big `PUT`:** a single `PUT` is limited to 5 GB by S3 and R2 themselves, and a failure at 4 GB sends all of it again; parts have no such limit (up to 5 TB) and resume per part.
- **Why a second call:** the bucket's own "complete" takes an XML list of parts; ours takes JSON and then checks the file's real size against `size`. R2 cannot sign it as a link (its pre-signed URLs cover `GET`, `HEAD`, `PUT` and `DELETE`, not the `POST` that completes), so one call through us serves S3 and R2 alike.
- **Why the bytes still skip us:** each part `PUT` goes from the caller to the bucket on its own signed link; we only start and finish the upload.
- **Part size:** 100 MB, or more when the file would need over 10,000 parts. All parts but the last are equal, as R2 requires.
- **Links:** signed locally for one key under a random prefix, so nothing is overwritten or guessable; upload links work 120 minutes.
- **We store and delete nothing.** Set two rules on the bucket: delete `uploads/` after some days, and abort incomplete multipart uploads after one day.
- **Errors:** `400` for a bad name, size, time or storage type, `404` for an unknown `upload_id`, `503` when no storage is set up.

## Instagram operations

Instagram posts a reel, an image, a story or a carousel. Each has different fields, so each gets its own call, with its own Swagger schema. (A `type` query parameter would need one schema that is every type at once, and Swagger could not say which fields go with which type.)

| Method | Path | Does |
|---|---|---|
| POST | `/api/accounts/{id}/instagram/reels` | Post a reel |
| POST | `/api/accounts/{id}/instagram/images` | Post an image |
| POST | `/api/accounts/{id}/instagram/stories` | Post a story (an image **or** a video) |
| POST | `/api/accounts/{id}/instagram/carousels` | Post a carousel |
| GET | `/api/accounts/{id}/instagram/posts` | List the account's posts (caption, type, link) |
| GET | `/api/accounts/{id}/instagram/posts/{post_id}` | Get a published post |

Status: [Uploads](#uploads). There is no delete and no change: Instagram does not allow them with this login ([instagram.md](instagram.md)). A story with text is not possible: stories take only an image or a video, so the text has to be in the picture.

What the server does for each: create the container at Instagram (`media_type` is set by the path), check it until Instagram says it is ready, publish it once, read back the link. The field-by-field meaning is in [knowledgebase/curl/instagram.md](../knowledgebase/curl/instagram.md).

### Reel
```http
POST /api/accounts/{id}/instagram/reels
X-API-Key: <key>
Content-Type: application/json
```
```json
{
  "video_url": "https://.../binary-search.mp4",
  "caption": "My caption #tag",
  "cover_url": "https://.../cover.jpg",
  "share_to_feed": true
}
```
Required: `video_url`. Optional: `caption`, `cover_url`, `thumb_offset`, `share_to_feed`, `audio_name`, `user_tags`, `collaborators`, `location_id`, `is_ai_generated`, `trial_params`.

### Image
```http
POST /api/accounts/{id}/instagram/images
```
```json
{ "image_url": "https://.../photo.jpg", "caption": "My caption", "alt_text": "What the picture shows" }
```
Required: `image_url`. Optional: `caption`, `alt_text`, `user_tags`, `collaborators`, `location_id`, `is_ai_generated`.

### Story
```http
POST /api/accounts/{id}/instagram/stories
```
```json
{ "image_url": "https://.../story.jpg" }
```
or
```json
{ "video_url": "https://.../story.mp4" }
```
Required: exactly one of `image_url` or `video_url` (`400` if neither or both). Optional: `user_tags`. No caption.

### Carousel
```http
POST /api/accounts/{id}/instagram/carousels
```
```json
{
  "caption": "My caption",
  "items": [
    { "image_url": "https://.../1.jpg", "alt_text": "First picture" },
    { "video_url": "https://.../2.mp4" }
  ]
}
```
Required: `items`, 2 to 20, each with exactly one of `image_url` or `video_url`. Optional: `caption`, `collaborators`, `location_id`, `is_ai_generated`. Each item also takes `alt_text` and `user_tags`. The server creates a container per item, then the carousel container, waits, and publishes.

### List posts
```http
GET /api/accounts/{id}/instagram/posts?limit=25&after=<cursor>
```
**Response** `200`: `data` (each post with `id`, `caption`, `media_type`, `media_product_type`, `permalink`, `timestamp`, `thumbnail_url` for a video, `media_url` for an image; these links expire, so read them fresh) and `paging`, as Instagram returns them; `after` is the cursor from `paging`. Newest first. This is how a caller finds a post's `post_id` from its caption.

### Get a post
```http
GET /api/accounts/{id}/instagram/posts/{post_id}
```
**Response** `200`: `id`, `permalink`, `media_type`, `media_product_type`, `timestamp`, as Instagram returns them.

## YouTube operations

A video and a Short are the same call: a video that is square or vertical and up to 3 minutes becomes a Short by itself; there is no flag. The field-by-field meaning is in [knowledgebase/curl/youtube.md](../knowledgebase/curl/youtube.md).

| Method | Path | Does |
|---|---|---|
| POST | `/api/accounts/{id}/youtube/videos` | Upload a video (an upload, see [Uploads](#uploads)) |
| GET | `/api/accounts/{id}/youtube/videos` | List the channel's videos |
| GET | `/api/accounts/{id}/youtube/videos/{video_id}` | Get a video |
| PUT | `/api/accounts/{id}/youtube/videos/{video_id}` | Change a video |
| DELETE | `/api/accounts/{id}/youtube/videos/{video_id}` | Delete a video (permanent) |

### Upload a video
```http
POST /api/accounts/{id}/youtube/videos?notifySubscribers=false
X-API-Key: <key>
Content-Type: application/json
```
```json
{
  "video_url": "https://.../binary-search.mp4",
  "thumbnail_url": "https://.../cover.jpg",
  "snippet": { "title": "Binary search", "description": "About the video", "tags": ["dsa"], "categoryId": "22" },
  "status": { "privacyStatus": "private", "selfDeclaredMadeForKids": false }
}
```
`video_url` and `thumbnail_url` are ours; everything else is YouTube's `videos.insert` body, unchanged (`snippet`, `status`, `recordingDetails`, `localizations`, ...). Required: `video_url`. Optional: `thumbnail_url` (the cover, set after YouTube has processed the video) and the query parameter `notifySubscribers`. Left-out `status.privacyStatus` means **public**, as at YouTube, so send it.

The server asks YouTube for an upload address, sends the file in pieces (resuming from the byte YouTube has after any break), and when a cover was given waits for YouTube to process the video and sets it. `PUBLISHED` means the file has arrived and the video exists; YouTube may still be processing it. `post_id` is the video ID.

### List videos
```http
GET /api/accounts/{id}/youtube/videos?maxResults=25&pageToken=<token>
```
**Response** `200`: `items` (each with `snippet.title`, `snippet.description`, `snippet.resourceId.videoId`, `snippet.publishedAt`, `status.privacyStatus`), `nextPageToken` and `pageInfo`, as YouTube returns them. Newest first. `pageToken` is the `nextPageToken` of the page before. The `videoId` is the `video_id` of the other calls.

### Get a video
`GET` returns `200` with the video as YouTube returns it (`snippet`, `status`, `processingDetails`); `404` if YouTube has no such video.

### Change a video
```http
PUT /api/accounts/{id}/youtube/videos/{video_id}
```
```json
{ "snippet": { "title": "New title", "categoryId": "22", "description": "Send it again", "tags": ["dsa"] }, "status": { "privacyStatus": "public" } }
```
The body is the `videos.update` body without `id`; the video comes from the path. **Every part you send replaces the old part**: a `description` or `tags` left out of a sent `snippet` is emptied, and `snippet` always needs `title` and `categoryId`. So read the video first and send back what should stay. `publishAt` needs `privacyStatus` `private` in the same request. **Response** `200`: the video.

### Delete a video
`DELETE` returns `204`. It cannot be undone.

## LinkedIn operations

LinkedIn posts for the signed-in member. Each post type has different fields, so each gets its own call. The body is LinkedIn's `POST /rest/posts` body, unchanged, except that **we set `author`** (the account) and `lifecycleState` (`PUBLISHED`, the only value LinkedIn accepts) and **the links to files replace LinkedIn's image, video and document IDs**: we upload the file and put the ID in. The field-by-field meaning is in [knowledgebase/curl/linkedin.md](../knowledgebase/curl/linkedin.md).

| Method | Path | Does |
|---|---|---|
| POST | `/api/accounts/{id}/linkedin/texts` | A text post |
| POST | `/api/accounts/{id}/linkedin/images` | One image, or 2 to 20 |
| POST | `/api/accounts/{id}/linkedin/videos` | A video |
| POST | `/api/accounts/{id}/linkedin/documents` | A document (PDF, slides) |
| POST | `/api/accounts/{id}/linkedin/articles` | A link with a card |
| POST | `/api/accounts/{id}/linkedin/polls` | A poll |
| POST | `/api/accounts/{id}/linkedin/reshares` | Share someone's post |
| GET | `/api/accounts/{id}/linkedin/posts/{post_id}` | Get a post (not confirmed, see below) |
| PUT | `/api/accounts/{id}/linkedin/posts/{post_id}` | Change the text of a post |
| DELETE | `/api/accounts/{id}/linkedin/posts/{post_id}` | Delete a post |

All the POST calls are uploads ([Uploads](#uploads)), also the ones without a file, so every platform answers in the same way. `post_id` is the post URN (`urn:li:share:123`); put it in the path URL-encoded.

**Fields every POST takes** (all LinkedIn's): `commentary` (the text; see the escaping rule in the knowledgebase), `visibility`, `distribution`, `isReshareDisabledByAuthor`, `contentCallToActionLabel`, `contentLandingPage`. Not sent by the caller: `author`, `lifecycleState`. The examples below show only the fields of each type.

### Text
```json
{ "commentary": "My post text", "visibility": "PUBLIC", "distribution": { "feedDistribution": "MAIN_FEED", "targetEntities": [], "thirdPartyDistributionChannels": [] } }
```
Required: `commentary`.

### Images
```json
{ "commentary": "My caption", "visibility": "PUBLIC", "distribution": { "feedDistribution": "MAIN_FEED" },
  "images": [ { "image_url": "https://.../1.jpg", "altText": "First" }, { "image_url": "https://.../2.jpg", "altText": "Second" } ] }
```
Required: `images`, 1 to 20, each with `image_url`. One image is sent as `content.media`, two or more as `content.multiImage`.

### Video
```json
{ "commentary": "My caption", "visibility": "PUBLIC", "distribution": { "feedDistribution": "MAIN_FEED" },
  "video_url": "https://.../v.mp4", "title": "Video title", "thumbnail_url": "https://.../cover.jpg", "captions_url": "https://.../v.srt" }
```
Required: `video_url`. Optional: `title`, `thumbnail_url` (the cover), `captions_url` (an SRT file, English). The server sends the video in parts, finishes the upload and waits for LinkedIn to process it before it posts.

### Document
```json
{ "commentary": "Slides", "visibility": "PUBLIC", "distribution": { "feedDistribution": "MAIN_FEED" },
  "document_url": "https://.../slides.pdf", "title": "Quarterly slides" }
```
Required: `document_url`, `title`.

### Article (link)
```json
{ "commentary": "Worth a read", "visibility": "PUBLIC", "distribution": { "feedDistribution": "MAIN_FEED" },
  "article": { "source": "https://example.com/post", "title": "Post title", "description": "Short summary", "thumbnail_url": "https://.../card.jpg" } }
```
Required: `article.source`. LinkedIn does not read the page: title, description and picture are what you send.

### Poll
```json
{ "commentary": "Vote", "visibility": "PUBLIC", "distribution": { "feedDistribution": "MAIN_FEED" },
  "poll": { "question": "Which colour?", "options": [ { "text": "Red" }, { "text": "Blue" } ], "settings": { "duration": "THREE_DAYS" } } }
```
Required: `poll`. A poll cannot be edited later.

### Reshare
```json
{ "commentary": "Good point", "visibility": "PUBLIC", "distribution": { "feedDistribution": "MAIN_FEED" },
  "reshareContext": { "parent": "urn:li:share:123" } }
```
Required: `reshareContext.parent`.

### Get, change, delete
- **List** is not offered: LinkedIn lists a member's posts only with `r_member_social`, which it gives to approved apps. If the app is approved later, a list call is added in the same shape as Instagram's.
- **Get** returns `200` with the post as LinkedIn returns it. **Not confirmed for us:** reading posts needs `r_member_social`, which LinkedIn gives only to approved apps. If LinkedIn refuses, its refusal is returned.
- **Change** `PUT` takes `{ "commentary": "New text" }` and may also take `contentCallToActionLabel` and `contentLandingPage`; nothing else can be changed, and a poll cannot. **Response** `204`.
- **Delete** returns `204`, also when the post is already gone.
