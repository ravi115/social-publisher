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
    "post_types": ["VIDEO"], "operations": ["PUBLISH", "GET", "DELETE"] },
  { "platform": "LINKEDIN", "registered": true,
    "app_config": { "client_id": "", "client_secret": "", "scope": "", "Linkedin-Version": "", "X-Restli-Protocol-Version": "" },
    "post_types": ["TEXT", "IMAGE", "CAROUSEL", "VIDEO"], "operations": ["PUBLISH", "DELETE"] },
  { "platform": "INSTAGRAM", "registered": false,
    "app_config": { "client_id": "", "client_secret": "", "config_id": "", "api_version": "" },
    "post_types": ["IMAGE", "REEL", "CAROUSEL", "STORY"], "operations": ["PUBLISH", "GET"] }
]
```
| Field | Meaning |
|---|---|
| `registered` | Whether this installation has stored app credentials for the platform |
| `app_config` | The keys to send when registering, with empty values |
| `post_types` | What can be posted: `TEXT`, `IMAGE`, `CAROUSEL` (several items in one post), `VIDEO`, `REEL`, `STORY` |
| `operations` | What we can do with a post on that platform: `PUBLISH`, `GET`, `DELETE` |

`post_types` and `operations` come from the code: each platform's definition lists what it offers. You do not register them, and they are not stored in the database. Posting itself is a later part.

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

**Status: design, for review.** Each platform has its **own** upload API under `/api/accounts/{id}/<platform>/...`. We do not build one common post format: Instagram, YouTube and LinkedIn take different fields and have different limits. We are a thin proxy:

- The request body is the **platform's own fields, unchanged**. We add nothing and rename nothing, so any option the platform supports works without a code change.
- We check only what we need to call the platform: the account exists, belongs to this platform and is `CONNECTED`, the platform is enabled, and the field that names the file is present.
- Everything else (file size, shape, caption length, quota, permissions) is decided by the platform. Its error is returned as it is, so the caller sees what to fix.
- We do not host files. The caller sends public HTTPS links.
- We do not check for duplicates. The same request sent twice is two posts, as on the platform itself.

## Uploads
Every upload, on every platform, works the same way:

1. The caller sends the platform's fields. We save them and return `202` with an `upload_id` at once.
2. The server does the rest in the background and keeps the progress in the database ([architecture](architecture.md#instagram-operations)). A server restart does not lose it.
3. The caller reads the status with the `upload_id` until it is `PUBLISHED` or `FAILED`.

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
  "media_id": "18653741212011693",
  "permalink": "https://www.instagram.com/reel/DhHO196xgYV/",
  "error": null,
  "created_at": "2026-12-19T02:14:00Z",
  "updated_at": "2026-12-19T02:16:23Z"
}
```
| `status` | Meaning |
|---|---|
| `ACCEPTED` | Saved; the platform has not been told yet, or has just been |
| `PROCESSING` | The platform is processing the files |
| `PUBLISHING` | Being published now |
| `PUBLISHED` | Done; `media_id` and `permalink` are set |
| `FAILED` | Stopped; `error` says why |

`404` if the upload does not exist for that account. Uploads older than 30 days are found too: they are moved to a history table and read from there ([database](database.md#upload_archive)).

### List uploads
```http
GET /api/accounts/{id}/uploads?status=FAILED&page=0&size=50
X-API-Key: <key>
```
`status` and `post_type` are optional filters; `size` is at most 200. **Response** `200`
```json
{ "items": [ { "upload_id": "...", "post_type": "REEL", "status": "PUBLISHED", "permalink": "...", "created_at": "..." } ], "page": 0, "size": 50, "total": 1 }
```
Each item has the fields of the status call. It reads both the live and the history table, for the dashboard.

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

**What is retried.** A timeout or a platform `5xx` is tried again, up to 5 times, a little later each time. A platform `4xx` (a bad file, a limit, a missing permission) is not: the upload is `FAILED` at once. An upload also fails when the platform's container expires (24 hours).

**After a restart.** Each replica picks up unfinished uploads from the database and continues where they stopped. Publishing is never repeated: before publishing again, we ask the platform whether it already did.

## Instagram operations

Instagram posts a reel, an image, a story or a carousel. Each has different fields, so each gets its own call, with its own Swagger schema. (A `type` query parameter would need one schema that is every type at once, and Swagger could not say which fields go with which type.)

| Method | Path | Does |
|---|---|---|
| POST | `/api/accounts/{id}/instagram/reels` | Post a reel |
| POST | `/api/accounts/{id}/instagram/images` | Post an image |
| POST | `/api/accounts/{id}/instagram/stories` | Post a story (an image **or** a video) |
| POST | `/api/accounts/{id}/instagram/carousels` | Post a carousel |
| GET | `/api/accounts/{id}/instagram/posts/{media_id}` | Get a published post |

Status: [Uploads](#uploads). There is no delete: Instagram does not allow it with this login ([instagram.md](instagram.md)). A story with text is not possible: stories take only an image or a video, so the text has to be in the picture.

**Response of every upload call** `202`
```json
{ "upload_id": "5d0c6a2e-8f3b-4c19-9a47-1e2f3a4b5c6d", "status": "ACCEPTED" }
```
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

### Get a post
```http
GET /api/accounts/{id}/instagram/posts/{media_id}
```
**Response** `200`: `id`, `permalink`, `media_type`, `media_product_type`, `timestamp`, as Instagram returns them.

### Errors of the calls above
| Status | When |
|---|---|
| `400` | A field we check is missing or wrong; the account is not an Instagram account |
| `401` | Missing or wrong `X-API-Key` |
| `404` | Unknown account |
| `409` | The account is not `CONNECTED` (expired or revoked); the user has to connect again |
| `503` | Instagram is disabled by the admin; `detail` is its message |
| `502` | (Get a post) Instagram did not answer; a refusal is returned with Instagram's own status and message |

Errors that happen while an upload runs are not returned by the `POST`; they appear on the status ([Failures](#failures)).

**Later:** YouTube and LinkedIn get their own sections, in the same shape.
