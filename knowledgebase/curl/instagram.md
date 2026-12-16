# Instagram API calls (your own professional account)

Image, reel, carousel and story posts; get a post. From the official docs, checked 2026-12-15. None of these calls has been run yet.

> [!CAUTION]
> Meta's migration guide says newly created apps **can't** set up "Instagram API with Instagram Login", used below; its "Create an app" page says it is added automatically. Check the app dashboard first.

## Setup
- Developer portal: https://developers.facebook.com/apps/
- Create an app, add **Instagram**, open **API setup with Instagram login**, add your professional account as a tester.
- Register the callback URL `https://<your domain>/social-publisher/callback/instagram` (domain not chosen yet; not GitHub Pages, which cannot run the app).
- Keep the **Instagram** App ID and App Secret (from the business login settings).
- Docs: [sign-in](https://developers.facebook.com/documentation/instagram-platform/instagram-api-with-instagram-login/business-login), [publishing](https://developers.facebook.com/documentation/instagram-platform/content-publishing)

---

## Sign in

### S1. Ask the user to approve
```http
GET https://www.instagram.com/oauth/authorize
    ?client_id=<app_id>
    &redirect_uri=<callback URL>
    &response_type=code
    &state=<random>
    &scope=instagram_business_basic,instagram_business_content_publish
```
**Response:** browser returns to `<callback URL>?code=<code>&state=<state>#_` (drop `#_`)

### S2. Get a 1-hour token
```http
POST https://api.instagram.com/oauth/access_token
Content-Type: multipart/form-data
```
**Request**
```http
client_id=<app_id>
client_secret=<app_secret>
grant_type=authorization_code
redirect_uri=<callback URL>
code=<code>
```
**Response** `200`
```json
{ "data": [ { "access_token": "<short token>", "user_id": "<id>", "permissions": "..." } ] }
```

### S3. Swap for a 60-day token
```http
GET https://graph.instagram.com/access_token
    ?grant_type=ig_exchange_token&client_secret=<app_secret>&access_token=<short token>
```
**Response** `200`
```json
{ "access_token": "<long token>", "token_type": "bearer", "expires_in": 5183944 }
```

### S4. Renew (token older than 24 hours, not expired)
```http
GET https://graph.instagram.com/refresh_access_token
    ?grant_type=ig_refresh_token&access_token=<long token>
```
**Response:** same shape as S3.

### S5. Who is the user
```http
GET https://graph.instagram.com/v27.0/me?fields=user_id,username
Authorization: Bearer <access_token>
```
**Response** `200`
```json
{ "data": [ { "user_id": "<ig_user_id>", "username": "<name>" } ] }
```

---

## How every post works
Create a **container** → wait until it is ready → **publish** it. Instagram downloads each file from a public HTTPS URL.

### P1. Create a container
```http
POST https://graph.instagram.com/v27.0/<ig_user_id>/media
Authorization: Bearer <access_token>
Content-Type: application/json
```
**Response** `200` (same for every type)
```json
{ "id": "<container_id>" }
```

**Request: image**
```json
{ "image_url": "<public url>", "caption": "My caption", "alt_text": "What the picture shows" }
```

**Request: reel**
```json
{
  "media_type": "REELS",
  "video_url": "<public url>",
  "caption": "My caption #tag",
  "cover_url": "<public url of cover picture>",
  "share_to_feed": true
}
```

**Request: story** (image or video)
```json
{ "media_type": "STORIES", "image_url": "<public url>" }
```
```json
{ "media_type": "STORIES", "video_url": "<public url>" }
```

**Request: carousel** — first one container per item (no caption):
```json
{ "is_carousel_item": true, "image_url": "<public url>" }
```
```json
{ "is_carousel_item": true, "media_type": "VIDEO", "video_url": "<public url>" }
```
then one container for the whole post:
```json
{ "media_type": "CAROUSEL", "children": "<id_1>,<id_2>", "caption": "My caption" }
```

| Option | Applies to | Notes |
|---|---|---|
| `caption` | image, reel, carousel | 2,200 characters, 30 hashtags, 20 mentions |
| `alt_text` | image, carousel image | 1,000 characters |
| `cover_url` | reel | JPEG cover picture |
| `thumb_offset` | reel | Or pick a frame (milliseconds); `cover_url` wins |
| `share_to_feed` | reel | `true`, `false` |
| `user_tags` | image, reel, story | Tag public accounts |
| `collaborators` | image, reel, carousel | Up to 3 |
| `location_id` | image, reel, carousel | Place ID |
| `is_ai_generated` | image, reel, carousel | `true`, `false` |

Polls and comment prompts need Facebook Login, so they are not available here. Stories take no stickers.

### P2. Wait until ready
```http
GET https://graph.instagram.com/v27.0/<container_id>?fields=status_code
Authorization: Bearer <access_token>
```
**Response** `200`
```json
{ "status_code": "FINISHED", "id": "<container_id>" }
```
Check once a minute for up to 5 minutes. `IN_PROGRESS` wait; `FINISHED` publish; `ERROR` or `EXPIRED` start again; `PUBLISHED` already posted.

### P3. Publish
```http
POST https://graph.instagram.com/v27.0/<ig_user_id>/media_publish
Authorization: Bearer <access_token>
Content-Type: application/json
```
**Request**
```json
{ "creation_id": "<container_id>" }
```
**Response** `200`
```json
{ "id": "<media_id>" }
```

---

## Get a post
```http
GET https://graph.instagram.com/v27.0/<media_id>?fields=id,permalink,media_type,timestamp
Authorization: Bearer <access_token>
```
**Response** `200`
```json
{ "id": "<media_id>", "permalink": "<link>", "media_type": "IMAGE", "timestamp": "2026-12-15T10:00:00+0000" }
```

## Delete a post
> **Not available to us.** Delete is offered only with Facebook Login, not Instagram Login. Posts must be deleted in the Instagram app.

---

## Limits
| Item | Limit |
|---|---|
| Image | **JPEG only**, 8 MB, shape 4:5 to 1.91:1 |
| Reel | MP4 or MOV, 3 seconds to 15 minutes, 300 MB |
| Story video | 3 to 60 seconds, 100 MB |
| Carousel | Up to 20 items (one error message says 10) |
| Posts per day | 50 or 100 (the docs disagree) |
| Container | Expires after 24 hours |

---

## Use cases: what we call

```text
CONNECT ACCOUNT
  S1 authorize -> S2 access_token -> S3 long token -> S5 me
  (S4 renews the token before 60 days)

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
  not possible with Instagram Login
```
