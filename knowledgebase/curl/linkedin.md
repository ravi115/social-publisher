# LinkedIn API calls (personal profile)

Text, image, multi-image, video, document, link and poll posts; reshare; get; delete. From Microsoft's official LinkedIn docs, checked 2026-12-19. None of these calls has been run yet.

## Setup
- Developer portal: https://www.linkedin.com/developers/apps
- Create the app (a LinkedIn Page is required to own it), then add the products **Sign In with LinkedIn using OpenID Connect** and **Share on LinkedIn**.
- Register the callback URL: `https://<your domain>/social-publisher/callback/linkedin`.
- Keep the **Client ID** and **Client Secret**.
- Docs: [sign-in](https://learn.microsoft.com/en-us/linkedin/shared/authentication/authorization-code-flow), [posts](https://learn.microsoft.com/en-us/linkedin/marketing/community-management/shares/posts-api), [images](https://learn.microsoft.com/en-us/linkedin/marketing/community-management/shares/images-api), [videos](https://learn.microsoft.com/en-us/linkedin/marketing/community-management/shares/videos-api), [documents](https://learn.microsoft.com/en-us/linkedin/marketing/community-management/shares/documents-api), [multi-image](https://learn.microsoft.com/en-us/linkedin/marketing/community-management/shares/multiimage-post-api), [polls](https://learn.microsoft.com/en-us/linkedin/marketing/community-management/shares/poll-post-api), [versions](https://learn.microsoft.com/en-us/linkedin/marketing/versioning)

**Common headers** (called "REST headers" below):
```http
Authorization: Bearer <access_token>
Linkedin-Version: 202611
X-Restli-Protocol-Version: 2.0.0
Content-Type: application/json
```
`Linkedin-Version` is a month (`YYYYMM`). 202611 is the latest. Each version is kept for at least a year; a missing or retired one is rejected.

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
**Response:** browser returns to `<callback URL>?code=<code>&state=<state>`. The code lives 30 minutes. `w_member_social` is what allows posting for the member.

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
**Response** `200`
```json
{ "access_token": "<token>", "expires_in": 5184000, "scope": "openid,profile,w_member_social" }
```
The token lasts 60 days. Refresh tokens exist only for a limited set of partners, so the user signs in again.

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

## Upload: the steps

- **Text, link, poll, reshare:** no file. One call: publish (P1).
- **Image, several images, document, video:** first send the file, then publish a post that points to it.
  1. **Ask for an upload address** (`initializeUpload`). LinkedIn answers with an address and the file's ID (a URN).
  2. **Send the file** to the address.
  3. **Wait** until the file's status is `AVAILABLE` (video, and others when needed).
  4. **Publish** (P1) with that URN in `content`.

A file that is uploaded and never used in a post is simply left unused.

---

## P1. Publish a post (every type)
```http
POST https://api.linkedin.com/rest/posts
<REST headers>
```
**Response** `201`, no body
```http
x-restli-id: urn:li:share:<post_id>
```
(The ID may also be `urn:li:ugcPost:...`.) The fields below are common to every type; the `content` block differs per type.

```jsonc
{
  "author": "urn:li:person:<person_id>",   // required: who posts (the signed-in member)
  "commentary": "My post text #hashtag",   // the text of the post (see escaping below)
  "visibility": "PUBLIC",                  // PUBLIC, CONNECTIONS, LOGGED_IN
  "distribution": {                        // required
    "feedDistribution": "MAIN_FEED",       // MAIN_FEED = shown in feeds; NONE = not in feeds
    "targetEntities": [],                  // limit to an audience (needs more than 300 members); empty = everyone
    "thirdPartyDistributionChannels": []   // empty = not shared outside LinkedIn
  },
  "lifecycleState": "PUBLISHED",           // required; PUBLISHED is the only value accepted on create
  "isReshareDisabledByAuthor": false,      // true = others cannot reshare it
  "contentCallToActionLabel": "LEARN_MORE",// optional button: APPLY, DOWNLOAD, LEARN_MORE, SIGN_UP, SUBSCRIBE, REGISTER, JOIN, ATTEND, REQUEST_DEMO, SEE_MORE, BUY_NOW, SHOP_NOW, VIEW_QUOTE
  "contentLandingPage": "https://..."      // optional: where that button goes
}
```
**Escaping in `commentary`:** every one of these characters must have a backslash in front of it, even when it is plain text: `\ | { } @ [ ] ( ) < > # * _ ~`. A hashtag is written `{hashtag|\#|MyTag}`; a mention is `@[Name](urn:li:organization:<id>)`. The length limit is not stated in the docs (LinkedIn answers `FIELD_LENGTH_TOO_LONG`).

### A) Text post
The common fields only, no `content`.

### B) Image post
Upload the image first (I1, I2), then add:
```jsonc
"content": {
  "media": {
    "id": "urn:li:image:<image_id>",       // required: the uploaded image
    "altText": "What the picture shows"    // screen-reader text
  }
}
```

### C) Several images (2 to 20)
Upload each image first, then add:
```jsonc
"content": {
  "multiImage": {
    "images": [                            // 2 to 20, in this order
      { "id": "urn:li:image:<id_1>", "altText": "First" },
      { "id": "urn:li:image:<id_2>", "altText": "Second" }
    ]
  }
}
```

### D) Video post
Upload the video first (V1 to V5), then add:
```jsonc
"content": {
  "media": {
    "id": "urn:li:video:<video_id>",       // required: the uploaded video
    "title": "Video title"                 // title shown on the video
  }
}
```

### E) Document post (PDF, slides)
Upload the document first (D1, D2), then add:
```jsonc
"content": {
  "media": {
    "id": "urn:li:document:<document_id>", // required: the uploaded document
    "title": "Quarterly slides"            // required: title shown on the document
  }
}
```

### F) Link (article) post
```jsonc
"content": {
  "article": {
    "source": "https://example.com/post",  // required: the link
    "title": "Post title",                 // shown on the card
    "description": "Short summary",        // shown on the card
    "thumbnail": "urn:li:image:<image_id>" // card picture: an uploaded image (I1, I2)
  }
}
```
LinkedIn does **not** read the page for you: title, description and picture are what you send.

### G) Poll
```jsonc
"content": {
  "poll": {
    "question": "Which colour?",           // up to 140 characters
    "options": [                           // 2 to 4 options
      { "text": "Red" },                   // each up to 30 characters
      { "text": "Blue" }
    ],
    "settings": {
      "duration": "THREE_DAYS",            // ONE_DAY, THREE_DAYS, SEVEN_DAYS, FOURTEEN_DAYS
      "voteSelectionType": "SINGLE_VOTE"   // SINGLE_VOTE (default); MULTIPLE_VOTE is not supported yet
    }
  }
}
```
A poll cannot be edited after it is posted.

### H) Reshare someone's post
```jsonc
"reshareContext": { "parent": "urn:li:share:<post_id>" }   // the post to share; no content block
```

**Not available to organic posts:** carousel (ads only). A draft cannot be created: `lifecycleState` must be `PUBLISHED`.

---

## Files

### I1. Image: get an upload address
```http
POST https://api.linkedin.com/rest/images?action=initializeUpload
<REST headers>
```
**Request**
```jsonc
{ "initializeUploadRequest": { "owner": "urn:li:person:<person_id>" } }   // who owns the image
```
**Response** `200`
```json
{ "value": { "uploadUrl": "<upload url>", "uploadUrlExpiresAt": 1770000000000, "image": "urn:li:image:<image_id>" } }
```

### I2. Image: send the file
```http
PUT <upload url>
Authorization: Bearer <access_token>
```
**Request:** the image file. The image page does not spell out the method and headers; `PUT` of the raw file matches the video and document steps. **Response** `201`

### D1, D2. Document
```http
POST https://api.linkedin.com/rest/documents?action=initializeUpload
<REST headers>
```
**Request** `{ "initializeUploadRequest": { "owner": "urn:li:person:<person_id>" } }`
**Response** `200`: `{ "value": { "uploadUrl": "...", "document": "urn:li:document:<document_id>" } }`. Then `PUT` the file to `uploadUrl`. Response `201`.

### V1. Video: get upload addresses
```http
POST https://api.linkedin.com/rest/videos?action=initializeUpload
<REST headers>
```
**Request**
```jsonc
{
  "initializeUploadRequest": {
    "owner": "urn:li:person:<person_id>", // who owns the video
    "fileSizeBytes": 10485760,            // required: decides how many parts there are
    "uploadThumbnail": true,              // true: also get an address for a cover picture
    "uploadCaptions": false               // true: also get an address for a captions file
  }
}
```
**Response** `200`
```json
{
  "value": {
    "video": "urn:li:video:<video_id>",
    "uploadToken": "",
    "uploadUrlsExpireAt": 1770000000000,
    "uploadInstructions": [ { "firstByte": 0, "lastByte": 4194303, "uploadUrl": "<part url>" } ],
    "thumbnailUploadUrl": "<thumbnail url>",
    "captionsUploadUrl": "<captions url>"
  }
}
```
One entry per part of about 4 MB. Use the `firstByte` and `lastByte` LinkedIn gives; do not work them out. The addresses last about 30 days.

### V2. Video: send each part
```http
PUT <part url>
Content-Type: application/octet-stream
```
No `Authorization` header. **Request:** the bytes `firstByte` to `lastByte`. **Response** `200`, with an `ETag` header. Keep every ETag exactly as returned, in part order.

### V3. Video: send the cover picture (if `uploadThumbnail` was true)
```http
PUT <thumbnail url>
media-type-family: STILLIMAGE
Content-Type: application/octet-stream
```
**Request:** the image file. **Response** `201`

### V3b. Video: send captions (if `uploadCaptions` was true)
```http
POST <captions url>
Content-Type: multipart/form-data
```
**Request:** a `metadata` field `{ "format": "SRT", "locale": { "language": "EN", "country": "US", "variant": "AMERICAN" } }` and a `file` field with the captions. **Response** `201`. One file per video, English only.

### V4. Video: finish the upload
```http
POST https://api.linkedin.com/rest/videos?action=finalizeUpload
<REST headers>
```
**Request**
```jsonc
{
  "finalizeUploadRequest": {
    "video": "urn:li:video:<video_id>",
    "uploadToken": "",                          // as returned by V1
    "uploadedPartIds": ["<etag_1>", "<etag_2>"] // the ETags, in part order
  }
}
```
**Response** `200`

### V5. Video: wait until processed
```http
GET https://api.linkedin.com/rest/videos/urn%3Ali%3Avideo%3A<video_id>
<REST headers>
```
**Response** `200`
```json
{ "id": "urn:li:video:<video_id>", "status": "AVAILABLE" }
```
`status`: `WAITING_UPLOAD`, `PROCESSING`, `AVAILABLE`, `PROCESSING_FAILED` (then `processingFailureReason`). The docs give no check interval. Reading with only `w_member_social` may be refused; not confirmed for our app.

---

## Get a post
```http
GET https://api.linkedin.com/rest/posts/urn%3Ali%3Ashare%3A<post_id>
<REST headers>
```
> **Not confirmed for us.** Listing a member's posts needs `r_member_social`, which LinkedIn restricts to approved apps. Our app can return what it saved when publishing.

## Change a post
```http
POST https://api.linkedin.com/rest/posts/urn%3Ali%3Ashare%3A<post_id>
<REST headers>
X-RestLi-Method: PARTIAL_UPDATE
```
**Request**
```json
{ "patch": { "$set": { "commentary": "New text" } } }
```
**Response** `204`. Only the text, the button label and landing page can change; media and polls cannot.

## Delete a post
```http
DELETE https://api.linkedin.com/rest/posts/urn%3Ali%3Ashare%3A<post_id>
<REST headers>
X-RestLi-Method: DELETE
```
**Response** `204` (also when already deleted).

---

## Limits
| Item | Limit |
|---|---|
| Text | Length not stated in the docs |
| Several images | 2 to 20 |
| Image | JPG, PNG, GIF (up to 250 frames); under 36,152,320 pixels |
| Video | MP4; 3 seconds to 30 minutes; 75 KB to 500 MB (the same page also says 5 GB for `fileSizeBytes`) |
| Document | PDF, PPT, PPTX, DOC, DOCX; 100 MB and 300 pages |
| Poll | Question 140 characters; 2 to 4 options of 30 characters |
| Token | 60 days; no refresh |
| Calls | Daily limits per app and per member, not published; look in the developer portal. Over the limit: `429`. Resets at midnight UTC |
| Duplicates | No protection: a retried publish can make a second post |

## Open points
- **Posting as a member:** the docs for poll, document and link posts list the organisation case; we have not confirmed each type with `w_member_social` on a personal profile.
- **Image upload call:** method and headers not written on the images page.
- **Not run by us:** nothing here has been run against a real profile.

---

## Use cases: what we call

```text
CONNECT ACCOUNT
  S1 authorization -> S2 accessToken -> S3 userinfo

A) TEXT, LINK, POLL, RESHARE
  POST /rest/posts

B) IMAGE
  I1 initializeUpload -> I2 PUT image -> POST /rest/posts (content.media)

C) SEVERAL IMAGES
  (I1 -> I2) for each image -> POST /rest/posts (content.multiImage)

D) VIDEO with cover and captions
  V1 initializeUpload -> V2 PUT each part -> V3 PUT cover -> V3b captions
  -> V4 finalizeUpload -> V5 wait for AVAILABLE -> POST /rest/posts (content.media)

E) DOCUMENT
  D1 initializeUpload -> D2 PUT file -> POST /rest/posts (content.media with title)

F) CHANGE TEXT
  POST /rest/posts/{urn} (PARTIAL_UPDATE)

G) GET A POST
  not confirmed for us; return our saved record

H) DELETE A POST
  DELETE /rest/posts/{urn}
```
