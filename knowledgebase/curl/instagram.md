# Instagram API calls (your own professional account)

Image, reel, carousel and story posts; get a post. From Meta's official docs (content publishing guide, `ig-user/media`, `ig-user/media_publish`, `ig-container`, `content_publishing_limit`), checked 2026-12-19. The sign-in calls and the reel flow were run against the live app.

This uses **Facebook Login for Business, Unified login** (Meta App ID and secret, host `graph.facebook.com`). The person signs in with Facebook or Instagram and picks a business portfolio and Instagram account in Meta's own dialog. No Facebook Page is needed.

## Setup
- Developer portal: https://developers.facebook.com/apps/
- Add the Instagram account's owner as a tester (role on the app) until Meta approves the app.
- Use the **Instagram API (Unified Login)** configuration (Facebook Login for Business > Configurations) with `instagram_basic` and `instagram_content_publish`. Keep its ID (`config_id`).
- Add `https://<your domain>/social-publisher/callback/instagram` to **Valid OAuth Redirect URIs** (Facebook Login for Business > Settings).
- Keep the **Meta App ID** and **App Secret** (App settings > Basic).

### S2. What was granted
```http
GET https://graph.facebook.com/v27.0/debug_token?input_token=<access_token>&access_token=<app_id>|<app_secret>
```
**Response** `200`
```json
{ "data": { "is_valid": true, "scopes": ["instagram_basic", "instagram_content_publish"] } }
```

### S3. Which Instagram accounts
```http
GET https://graph.facebook.com/v27.0/me/assigned_instagram_accounts?fields=id,username,name,profile_picture_url
Authorization: Bearer <access_token>
```
**Response** `200`
```json
{ "data": [ { "id": "<ig_user_id>", "username": "<name>" } ] }
```

---

## Upload: the steps (every post type)

1. **Host the files.** Instagram downloads each picture or video itself, so every file needs a public HTTPS URL (we use a short-lived signed storage URL).
2. **Create a container** (P1). It says what to post. The response is a container id. A single post needs one container; a carousel needs one per item plus one for the whole post.
3. **Wait until ready** (P2). Instagram processes the files. Poll `status_code` until `FINISHED`.
4. **Publish** (P3). Posts the container. Do this **once**; a second call makes a duplicate post.
5. **Get the link** (Get a post).

Container ids expire after 24 hours. Check the day's quota first with Q1 if posting in bulk.

---

## P1. Create a container

```http
POST https://graph.facebook.com/v27.0/<ig_user_id>/media
Authorization: Bearer <access_token>
Content-Type: application/json
```
**Response** `200` (same for every type)
```json
{ "id": "<container_id>" }
```

### A) Image post
```jsonc
{
  "image_url": "<public url>",          // required: the picture (JPEG only)
  "caption": "My caption #tag @user",   // text under the post
  "alt_text": "What the picture shows", // screen-reader text
  "user_tags": [                        // tag people in the picture
    { "username": "someone", "x": 0.5, "y": 0.5 }  // x, y required: 0.0 to 1.0 from top left
  ],
  "collaborators": ["friend1", "friend2"], // invite up to 3 co-authors
  "location_id": "<place id>",          // tag a place
  "is_ai_generated": true               // label as made with AI
}
```
Only `image_url` is required.

### B) Reel
```jsonc
{
  "media_type": "REELS",                // required: makes it a reel
  "video_url": "<public url>",          // required: the video
  "caption": "My caption #tag",         // text under the reel
  "cover_url": "<public url>",          // cover picture (JPEG, 9:16)
  "thumb_offset": 25000,                // or: take the cover from this millisecond; cover_url wins if both
  "share_to_feed": true,                // also show in the profile grid; false = Reels tab only
  "audio_name": "Original audio name",  // rename the audio track (once only)
  "user_tags": [ { "username": "someone" } ], // tag people (no x, y for video)
  "collaborators": ["friend1"],         // up to 3 co-authors
  "location_id": "<place id>",          // tag a place
  "is_ai_generated": false,             // label as made with AI
  "trial_params": {                     // trial reel: shown to non-followers first
    "graduation_strategy": "MANUAL"     // MANUAL, or SS_PERFORMANCE (auto-share when it does well)
  }
}
```
Only `media_type` and `video_url` are required.

**Large file (resumable upload)**: send the same body but replace `video_url` with `"upload_type": "resumable"`. The response also carries `"uri"`. Then upload the bytes to that address:
```http
POST https://rupload.facebook.com/ig-api-upload/v27.0/<container_id>
Authorization: OAuth <access_token>
offset: 0
file_size: <bytes>
```
with the file as the body, or the header `file_url: <public url>` and no body. Success: `{ "success": true }`. Meta's guide says this is for apps using Facebook Login for Business; **not yet tried by us**.

### C) Story, image
```jsonc
{
  "media_type": "STORIES",              // required: makes it a story
  "image_url": "<public url>",          // required: the picture (JPEG, 9:16 best)
  "user_tags": [ { "username": "someone", "x": 0.5, "y": 0.5 } ] // tag people; x, y optional here
}
```

### D) Story, video
```jsonc
{
  "media_type": "STORIES",              // required
  "video_url": "<public url>",          // required: 3 to 60 seconds
  "user_tags": [ { "username": "someone" } ] // tag people
}
```
Stories take **no caption, alt text, collaborators or stickers** (link, poll, location). They disappear after 24 hours. Resumable upload also works: `media_type` `STORIES` and `upload_type` `resumable` instead of `video_url`.

### E) Carousel (2 to 20 items, pictures, videos or both)
**Step 1: one container per item.** Items take no caption and no location.

Picture item:
```jsonc
{
  "is_carousel_item": true,             // required: this is part of a carousel
  "image_url": "<public url>",          // required: JPEG
  "alt_text": "What the picture shows", // screen-reader text
  "user_tags": [ { "username": "someone", "x": 0.5, "y": 0.5 } ] // tag people
}
```
Video item:
```jsonc
{
  "is_carousel_item": true,             // required
  "media_type": "VIDEO",                // required for a video item
  "video_url": "<public url>",          // required
  "user_tags": [ { "username": "someone" } ] // tag people
}
```
**Step 2: wait for each item** (P2) until `FINISHED`.

**Step 3: one container for the whole post.**
```jsonc
{
  "media_type": "CAROUSEL",             // required
  "children": "<id_1>,<id_2>,<id_3>",   // required: item container ids, in order, comma separated (max 20)
  "caption": "My caption #tag",         // text under the post
  "collaborators": ["friend1"],         // up to 3 co-authors
  "location_id": "<place id>",          // tag a place
  "is_ai_generated": false              // label as made with AI
}
```
Then wait (P2) and publish (P3) this last container. All items are cropped to the shape of the first one (default square). Reels cannot be carousel items.

### Rules per field
| Field | Rule |
|---|---|
| `caption` | 2,200 characters, 30 hashtags, 20 @mentions |
| `alt_text` | 1,000 characters, pictures only |
| `user_tags` | `x`, `y` between 0.0 and 1.0; required on pictures, ignored on video |
| `collaborators` | Up to 3 usernames; not on stories |
| `thumb_offset` | Milliseconds; default 0 |
| `audio_name` | Reels only; can be renamed once |

Polls and comment prompts need a different login, so they are not available here. Shopping tags are not supported.

---

## P2. Wait until ready
```http
GET https://graph.facebook.com/v27.0/<container_id>?fields=status_code,status
Authorization: Bearer <access_token>
```
**Response** `200`
```json
{ "status_code": "FINISHED", "id": "<container_id>" }
```
Check once a minute for up to 5 minutes (a 139 second reel took about 75 seconds).

| `status_code` | Meaning | Do |
|---|---|---|
| `IN_PROGRESS` | Still processing | Wait |
| `FINISHED` | Ready | Publish |
| `ERROR` | Failed; `status` holds the reason | Fix the file, start again |
| `EXPIRED` | Not published within 24 hours | Start again |
| `PUBLISHED` | Already posted | Stop |

## P3. Publish
```http
POST https://graph.facebook.com/v27.0/<ig_user_id>/media_publish
Authorization: Bearer <access_token>
Content-Type: application/json
```
**Request**
```jsonc
{ "creation_id": "<container_id>" }   // required: the single container, or the carousel container
```
**Response** `200`
```jsonc
{
  "id": "<media_id>",                 // the published post
  "config_issue": "USER_TAGGING_FAILURE" // only sometimes: published, but a caption or tag part failed
}
```

---

## Q1. Today's quota
```http
GET https://graph.facebook.com/v27.0/<ig_user_id>/content_publishing_limit?fields=quota_usage,config
Authorization: Bearer <access_token>
```
**Response** `200`
```json
{ "data": [ { "quota_usage": 2, "config": { "quota_total": 50, "quota_duration": 86400 } } ] }
```
Counts posts published through the API in the last 24 hours. A carousel counts as one.

## List the account's posts
```http
GET https://graph.facebook.com/v27.0/<ig_user_id>/media?fields=id,caption,media_type,media_product_type,permalink,timestamp,thumbnail_url,media_url&limit=25
Authorization: Bearer <access_token>
```
**Response** `200`: `data` (the posts, newest first) and `paging.cursors.after`; pass it as `&after=<cursor>` for the next page. Use it to find a post's `media_id` from its caption.

## Get a post
```http
GET https://graph.facebook.com/v27.0/<media_id>?fields=id,permalink,media_type,media_product_type,timestamp
Authorization: Bearer <access_token>
```
**Response** `200`
```json
{ "id": "<media_id>", "permalink": "<link>", "media_type": "VIDEO", "media_product_type": "REELS", "timestamp": "2026-12-19T02:16:23+0000" }
```
A published reel reports `media_type` `VIDEO`; use `media_product_type` (`REELS`, `STORY`, `FEED`) to tell them apart.

## Delete a post
> **Not available to us.** Meta documents delete only for the older Facebook Login setup, not for unified login. Posts must be deleted in the Instagram app.

---

## File limits
| Type | File |
|---|---|
| Image | JPEG only, 8 MB, shape 4:5 to 1.91:1, width 320 to 1440 px |
| Reel video | MP4 or MOV, H.264 or HEVC, AAC audio, 23 to 60 fps, 3 seconds to 15 minutes, 300 MB, 9:16 best |
| Reel cover | JPEG, 8 MB, 9:16 best |
| Story image | JPEG, 8 MB, 9:16 best |
| Story video | Same codecs as a reel, 3 to 60 seconds, 100 MB |
| Carousel | 2 to 20 items |

## Limits and open points
- **Posts per day:** Meta's pages say both 50 and 100. Read the real number from Q1.
- **Containers:** expire after 24 hours; at most 400 created per 24 hours.
- **Not verified by us:** resumable upload, `trial_params`, `user_tags` on reels, the carousel, image and story calls. Only the reel flow was run live (2026-12-19).

---

## Use cases: what we call

```text
CONNECT ACCOUNT
  dialog/oauth -> S2 access_token + debug_token -> S3 assigned_instagram_accounts

A) IMAGE
  P1 container(image_url) -> P2 wait -> P3 publish

B) REEL with cover
  P1 container(REELS, video_url, cover_url) -> P2 wait -> P3 publish

C) CAROUSEL
  P1 container for each item -> P2 wait for each
  -> P1 container(CAROUSEL, children) -> P2 wait -> P3 publish

D) STORY
  P1 container(STORIES) -> P2 wait -> P3 publish

E) GET A POST
  GET /<media_id>

F) DELETE A POST
  not possible with unified login
```
