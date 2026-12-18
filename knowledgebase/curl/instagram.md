# Instagram API calls (your own professional account)

Image, reel, carousel and story posts; get a post. From the official docs, checked 2026-12-15. The sign-in calls (S1 to S3) have not yet been run with the user-token login.

This uses **Facebook Login for Business** with a **user access token** (Meta App ID and secret, host `graph.facebook.com`). The Instagram account must be a Business or Creator account linked to a Facebook Page.

## Setup
- Developer portal: https://developers.facebook.com/apps/
- Create an app and add your Instagram account's owner as a tester (role on the app).
- Create a **login configuration** with access token type **User access token** and only `instagram_basic`, `instagram_content_publish`, `pages_show_list`, `pages_read_engagement`. Keep its ID (`config_id`).
- Register the callback URL `https://<your domain>/social-publisher/callback/instagram`.
- Keep the **Meta App ID** and **App Secret** (App settings > Basic).
- Docs: [authentication](https://developers.facebook.com/documentation/instagram-platform/instagram-api-with-unified-login/authentication), [publishing](https://developers.facebook.com/documentation/instagram-platform/content-publishing)

---

## Sign in

### S1. Ask the user to approve
```http
GET https://www.facebook.com/dialog/oauth
    ?client_id=<app_id>
    &config_id=<config_id>
    &redirect_uri=<callback URL>
    &response_type=code
    &state=<random>
```
**Response:** browser returns to `<callback URL>?code=<code>&state=<state>`

### S2. Get the token
```http
GET https://graph.facebook.com/v27.0/oauth/access_token
    ?client_id=<app_id>&client_secret=<app_secret>&redirect_uri=<callback URL>&code=<code>
```
**Response** `200`
```json
{ "access_token": "<token>" }
```
This is a short-lived token (about an hour).

### S2a. Long-lived token
```http
POST https://graph.facebook.com/v27.0/oauth/access_token
     grant_type=fb_exchange_token&client_id=<app_id>&client_secret=<app_secret>&fb_exchange_token=<short token>
```
**Response** `200`
```json
{ "access_token": "<token>", "token_type": "bearer", "expires_in": 5184000 }
```
About 60 days. We keep this one.

### S2b. What was granted
```http
GET https://graph.facebook.com/v27.0/debug_token?input_token=<access_token>&access_token=<app_id>|<app_secret>
```
**Response** `200`
```json
{ "data": { "is_valid": true, "scopes": ["instagram_basic", "instagram_content_publish", "pages_show_list", "pages_read_engagement"], "issued_at": 1797406772, "expires_at": 0 } }
```

### S3. Which Instagram accounts
```http
GET https://graph.facebook.com/v27.0/me/accounts?fields=instagram_business_account{id,username,name,profile_picture_url}&limit=100
Authorization: Bearer <access_token>
```
**Response** `200` (one entry per Page; a Page without Instagram has no `instagram_business_account`)
```json
{ "data": [ { "id": "<page_id>", "instagram_business_account": { "id": "<ig_user_id>", "username": "<name>" } } ],
  "paging": { "cursors": { "after": "<cursor>" }, "next": "<url>" } }
```
While `paging.next` is present, repeat with `&after=<cursor>`.

---

## How every post works
Create a **container** → wait until it is ready → **publish** it. Instagram downloads each file from a public HTTPS URL.

### P1. Create a container
```http
POST https://graph.facebook.com/v27.0/<ig_user_id>/media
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
GET https://graph.facebook.com/v27.0/<container_id>?fields=status_code
Authorization: Bearer <access_token>
```
**Response** `200`
```json
{ "status_code": "FINISHED", "id": "<container_id>" }
```
Check once a minute for up to 5 minutes. `IN_PROGRESS` wait; `FINISHED` publish; `ERROR` or `EXPIRED` start again; `PUBLISHED` already posted.

### P3. Publish
```http
POST https://graph.facebook.com/v27.0/<ig_user_id>/media_publish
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
GET https://graph.facebook.com/v27.0/<media_id>?fields=id,permalink,media_type,timestamp
Authorization: Bearer <access_token>
```
**Response** `200`
```json
{ "id": "<media_id>", "permalink": "<link>", "media_type": "IMAGE", "timestamp": "2026-12-15T10:00:00+0000" }
```

## Delete a post
> **Not available to us.** Meta documents delete only for the older Facebook Login setup, not for unified login. Posts must be deleted in the Instagram app.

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
  S1 dialog/oauth -> S2 access_token -> S2a long-lived token -> S3 me/accounts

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
