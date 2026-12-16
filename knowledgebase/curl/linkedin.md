# LinkedIn API calls (personal profile)

Text, image, multi-image and video posts. From the official docs, checked 2026-12-15. None of these calls has been run yet.

## Setup
- Developer portal: https://www.linkedin.com/developers/apps
- Create the app (a LinkedIn Page is required to own it), then add the products **Sign In with LinkedIn using OpenID Connect** and **Share on LinkedIn**.
- Register the callback URL: `https://<your domain>/social-publisher/callback/linkedin` (domain not chosen yet; not GitHub Pages, which cannot run the app).
- Keep the **Client ID** and **Client Secret**.
- Docs: [sign-in](https://learn.microsoft.com/en-us/linkedin/shared/authentication/authorization-code-flow), [posts](https://learn.microsoft.com/en-us/linkedin/marketing/community-management/shares/posts-api), [images](https://learn.microsoft.com/en-us/linkedin/marketing/community-management/shares/images-api), [videos](https://learn.microsoft.com/en-us/linkedin/marketing/community-management/shares/videos-api)

**Common headers** (called "REST headers" below):
```http
Authorization: Bearer <access_token>
Linkedin-Version: 202611
X-Restli-Protocol-Version: 2.0.0
Content-Type: application/json
```

---

## Sign in

### S1. Ask the user to approve
```http
GET https://www.linkedin.com/oauth/v2/authorization
    ?response_type=code
    &client_id=<client_id>
    &redirect_uri=<callback URL>
    &state=<random>
    &scope=openid profile w_member_social
```
**Response:** browser returns to `<callback URL>?code=<code>&state=<state>`

### S2. Get the token
```http
POST https://www.linkedin.com/oauth/v2/accessToken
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
**Response** `200` (token lasts 60 days; no refresh token for normal apps)
```json
{ "access_token": "<token>", "expires_in": 5184000, "scope": "openid,profile,w_member_social" }
```

### S3. Who is the user
```http
GET https://api.linkedin.com/v2/userinfo
Authorization: Bearer <access_token>
```
**Response** `200`
```json
{ "sub": "<person_id>", "name": "<full name>" }
```
The author of every post is `urn:li:person:<person_id>`.

---

## Publish a post (used by every post type)

```http
POST https://api.linkedin.com/rest/posts
<REST headers>
```
**Request** (text post)
```json
{
  "author": "urn:li:person:<person_id>",
  "commentary": "My post text #hashtag",
  "visibility": "PUBLIC",
  "distribution": { "feedDistribution": "MAIN_FEED", "targetEntities": [], "thirdPartyDistributionChannels": [] },
  "lifecycleState": "PUBLISHED",
  "isReshareDisabledByAuthor": false
}
```
**Response** `201`, no body
```http
x-restli-id: urn:li:share:<post_id>
```

| Option | Values |
|---|---|
| `commentary` | Text. These must be escaped with `\`: `\ \| { } @ [ ] ( ) < > # * _ ~` (leave `#` for hashtags) |
| `visibility` | `PUBLIC`, `CONNECTIONS`, `LOGGED_IN` |
| `distribution.feedDistribution` | `MAIN_FEED`, `NONE` |
| `isReshareDisabledByAuthor` | `true`, `false` |

For media posts, upload first, then add `content` to this same request.

---

## Image post

### I1. Get an upload URL
```http
POST https://api.linkedin.com/rest/images?action=initializeUpload
<REST headers>
```
**Request**
```json
{ "initializeUploadRequest": { "owner": "urn:li:person:<person_id>" } }
```
**Response** `200`
```json
{ "value": { "uploadUrl": "<upload url>", "image": "urn:li:image:<image_id>" } }
```

### I2. Send the image
```http
PUT <upload url>
Authorization: Bearer <access_token>
```
**Request:** the image file. **Response:** `201`

### I3. Publish
`POST /rest/posts`, adding:
```json
"content": { "media": { "id": "urn:li:image:<image_id>", "altText": "What the picture shows" } }
```

### Several images (2 to 20)
Run I1 and I2 for each image, then publish with:
```json
"content": { "multiImage": { "images": [
  { "id": "urn:li:image:<id_1>", "altText": "First" },
  { "id": "urn:li:image:<id_2>", "altText": "Second" }
] } }
```

---

## Video post

### V1. Get upload URLs
```http
POST https://api.linkedin.com/rest/videos?action=initializeUpload
<REST headers>
```
**Request**
```json
{ "initializeUploadRequest": {
    "owner": "urn:li:person:<person_id>",
    "fileSizeBytes": 10485760,
    "uploadThumbnail": true,
    "uploadCaptions": false
} }
```
**Response** `200` (one entry per 4 MB part)
```json
{ "value": {
    "video": "urn:li:video:<video_id>",
    "uploadToken": "",
    "uploadInstructions": [ { "firstByte": 0, "lastByte": 4194303, "uploadUrl": "<part url>" } ],
    "thumbnailUploadUrl": "<thumbnail url>"
} }
```

### V2. Send each part
```http
PUT <part url>
Content-Type: application/octet-stream
```
No `Authorization` header. **Request:** the bytes `firstByte` to `lastByte`. **Response:** `200` with an `etag` header. Keep every etag, in order.

### V3. Send the cover picture (only if `uploadThumbnail` is true)
```http
PUT <thumbnail url>
media-type-family: STILLIMAGE
Content-Type: application/octet-stream
```
**Request:** the image file. **Response:** `201`

### V4. Finish the upload
```http
POST https://api.linkedin.com/rest/videos?action=finalizeUpload
<REST headers>
```
**Request**
```json
{ "finalizeUploadRequest": { "video": "urn:li:video:<video_id>", "uploadToken": "", "uploadedPartIds": ["<etag_1>", "<etag_2>"] } }
```
**Response** `200`

### V5. Wait until processed
```http
GET https://api.linkedin.com/rest/videos/urn%3Ali%3Avideo%3A<video_id>
<REST headers>
```
**Response** `200`
```json
{ "id": "urn:li:video:<video_id>", "status": "AVAILABLE" }
```
`status`: `WAITING_UPLOAD`, `PROCESSING`, `AVAILABLE`, `PROCESSING_FAILED`. Not confirmed that our permission allows this call.

### V6. Publish
`POST /rest/posts`, adding:
```json
"content": { "media": { "id": "urn:li:video:<video_id>", "title": "Video title" } }
```

---

## Get a post
```http
GET https://api.linkedin.com/rest/posts/urn%3Ali%3Ashare%3A<post_id>
<REST headers>
```
> **Not available to us.** Reading your own member posts needs `r_member_social`, which LinkedIn has closed to new requests. Our app can only return what it saved when publishing.

## Delete a post
```http
DELETE https://api.linkedin.com/rest/posts/urn%3Ali%3Ashare%3A<post_id>
<REST headers>
X-RestLi-Method: DELETE
```
**Response** `204` (also when already deleted)

---

## Limits
| Item | Limit |
|---|---|
| Image | JPG, PNG, GIF; under 36,152,320 pixels |
| Video | MP4; 3 seconds to 30 minutes; up to 500 MB |
| Calls | 150 per member per day |
| Duplicates | No protection: never retry a publish after a timeout |

Also offered by LinkedIn and left out here: link, document and poll posts.

---

## Use cases: what we call

```text
CONNECT ACCOUNT
  S1 authorization -> S2 accessToken -> S3 userinfo

A) TEXT POST
  POST /rest/posts

B) IMAGE POST
  I1 initializeUpload -> I2 PUT image -> POST /rest/posts (content.media)

C) MULTI-IMAGE POST
  (I1 -> I2) for each image -> POST /rest/posts (content.multiImage)

D) VIDEO POST with cover
  V1 initializeUpload -> V2 PUT each part -> V3 PUT cover
  -> V4 finalizeUpload -> V5 wait for AVAILABLE -> POST /rest/posts (content.media)

E) GET A POST
  not possible on LinkedIn; return our saved record

F) DELETE A POST
  DELETE /rest/posts/{urn}
```
