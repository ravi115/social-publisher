# YouTube API calls (your own channel)

Upload a video with title, description and cover picture; get it; delete it. From the official docs, checked 2026-12-15. None of these calls has been run yet.

## Setup
- Developer console: https://console.cloud.google.com/
- Create a project, enable **YouTube Data API v3**, set up the consent screen (audience External), add yourself as a test user.
- Create a **Web application** OAuth client with the callback URL `https://<your domain>/social-publisher/callback/youtube` (domain not chosen yet; not GitHub Pages, which cannot run the app).
- Keep the **Client ID** and **Client Secret**.
- Docs: [sign-in](https://developers.google.com/identity/protocols/oauth2/web-server), [upload](https://developers.google.com/youtube/v3/guides/using_resumable_upload_protocol), [videos](https://developers.google.com/youtube/v3/docs/videos), [thumbnails](https://developers.google.com/youtube/v3/docs/thumbnails/set)

---

## Sign in

### S1. Ask the user to approve
```http
GET https://accounts.google.com/o/oauth2/v2/auth
    ?client_id=<client_id>
    &redirect_uri=<callback URL>
    &response_type=code
    &access_type=offline
    &prompt=consent
    &state=<random>
    &scope=https://www.googleapis.com/auth/youtube.force-ssl
```
**Response:** browser returns to `<callback URL>?code=<code>&state=<state>`

`youtube.force-ssl` is needed because delete is supported. The current code asks for narrower permissions that cannot delete.

### S2. Get the tokens
```http
POST https://oauth2.googleapis.com/token
Content-Type: application/x-www-form-urlencoded
```
**Request**
```http
grant_type=authorization_code
code=<code>
client_id=<client_id>
client_secret=<client_secret>
redirect_uri=<callback URL>
```
**Response** `200`
```json
{ "access_token": "<token>", "expires_in": 3920, "refresh_token": "<refresh>", "token_type": "Bearer" }
```

### S3. Renew the access token
`POST https://oauth2.googleapis.com/token`

**Request**
```http
grant_type=refresh_token
refresh_token=<refresh>
client_id=<client_id>
client_secret=<client_secret>
```
**Response** `200`
```json
{ "access_token": "<new token>", "expires_in": 3920, "token_type": "Bearer" }
```

### S4. Which channel
```http
GET https://www.googleapis.com/youtube/v3/channels?part=snippet&mine=true
Authorization: Bearer <access_token>
```
**Response** `200`
```json
{ "items": [ { "id": "<channel_id>", "snippet": { "title": "<channel name>" } } ] }
```

---

## Upload a video

### U1. Send the details, get an upload address
```http
POST https://www.googleapis.com/upload/youtube/v3/videos?uploadType=resumable&part=snippet,status
Authorization: Bearer <access_token>
Content-Type: application/json
X-Upload-Content-Length: <file size in bytes>
X-Upload-Content-Type: video/mp4
```
**Request**
```json
{
  "snippet": {
    "title": "My video",
    "description": "About the video",
    "tags": ["demo"],
    "categoryId": "22"
  },
  "status": {
    "privacyStatus": "private",
    "selfDeclaredMadeForKids": false
  }
}
```
**Response** `200`, no body
```http
Location: <upload url>
```

| Option | Values |
|---|---|
| `title` | Required by us; up to 100 characters |
| `description` | Up to 5,000 characters |
| `tags` | Optional; 500 characters in total |
| `categoryId` | Optional |
| `privacyStatus` | `private`, `unlisted`, `public`. **Always send it**: left out means public |
| `publishAt` | Optional schedule time; only with `private` |
| `selfDeclaredMadeForKids` | `true`, `false` |

### U2. Send the file
```http
PUT <upload url>
Authorization: Bearer <access_token>
Content-Type: video/mp4
```
**Request:** the video file. **Response** `201`
```json
{ "id": "<video_id>", "status": { "uploadStatus": "uploaded", "privacyStatus": "private" } }
```

### U2b. If the upload was interrupted
```http
PUT <upload url>
Content-Length: 0
Content-Range: bytes */<file size>
```
**Response** `308`, `Range: bytes=0-<last byte received>`. Send the rest from there.

### U3. Set the cover picture
```http
POST https://www.googleapis.com/upload/youtube/v3/thumbnails/set?videoId=<video_id>&uploadType=media
Authorization: Bearer <access_token>
Content-Type: image/jpeg
```
**Request:** the image file (JPEG or PNG). **Response** `200`
```json
{ "items": [ { "default": { "url": "https://i.ytimg.com/vi/<video_id>/default.jpg" } } ] }
```
Needs a verified channel.

---

## Get a video
```http
GET https://www.googleapis.com/youtube/v3/videos?part=snippet,status,processingDetails&id=<video_id>
Authorization: Bearer <access_token>
```
**Response** `200`
```json
{ "items": [ {
  "id": "<video_id>",
  "snippet": { "title": "My video", "description": "About the video" },
  "status": { "uploadStatus": "processed", "privacyStatus": "private" },
  "processingDetails": { "processingStatus": "succeeded" }
} ] }
```

## Delete a video
```http
DELETE https://www.googleapis.com/youtube/v3/videos?id=<video_id>
Authorization: Bearer <access_token>
```
**Response** `204`, no body. Permanent.

---

## Limits
| Item | Limit |
|---|---|
| File | 256 GB; 15 minutes unless the channel is verified |
| Uploads | 100 per day per Google project, shared by all users |
| App in "Testing" | Sign-in expires after 7 days |
| Unverified app | 100 users in total |
| Duplicates | No protection: resume the same upload address, do not start again |

---

## Use cases: what we call

```text
CONNECT ACCOUNT
  S1 auth -> S2 token -> S4 channels

BEFORE ANY CALL, if the access token has expired
  S3 token (refresh)

A) UPLOAD A VIDEO
  U1 POST videos (details) -> U2 PUT file

B) UPLOAD A VIDEO WITH COVER
  U1 POST videos -> U2 PUT file -> U3 POST thumbnails/set

C) GET A VIDEO
  GET videos?id=

D) DELETE A VIDEO
  DELETE videos?id=
```
