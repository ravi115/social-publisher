# YouTube API calls (your own channel)

Upload a video with its details and cover picture; change it; get it; delete it. From Google's official docs, checked 2026-12-19. None of these calls has been run yet.

## Setup
- Developer console: https://console.cloud.google.com/
- Create a project, enable **YouTube Data API v3**, set up the consent screen (audience External), add yourself as a test user.
- Create a **Web application** OAuth client with the callback URL `https://<your domain>/social-publisher/callback/youtube`.
- Keep the **Client ID** and **Client Secret**.
- Docs: [sign-in](https://developers.google.com/identity/protocols/oauth2/web-server), [videos.insert](https://developers.google.com/youtube/v3/docs/videos/insert), [resumable upload](https://developers.google.com/youtube/v3/guides/using_resumable_upload_protocol), [videos](https://developers.google.com/youtube/v3/docs/videos), [thumbnails.set](https://developers.google.com/youtube/v3/docs/thumbnails/set), [quota](https://developers.google.com/youtube/v3/determine_quota_cost)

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

`youtube.force-ssl` covers upload, update and delete. `access_type=offline` with `prompt=consent` makes Google return a refresh token; without `prompt=consent` it is only returned the first time.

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

### S3. Renew the access token (about every hour)
```http
POST https://oauth2.googleapis.com/token
```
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
`invalid_grant` means the user has to sign in again.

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

## Upload: the steps

1. **Start the upload (U1).** Send the video's details and its size. Google answers with an upload address.
2. **Send the file (U2).** `PUT` the bytes to that address. Google answers with the video's ID.
3. **Interrupted? (U2b).** Ask Google how much arrived and send only the rest. Never start over: the same file would be a second video.
4. **Set the cover picture (U3)**, after the video has been processed. Optional.
5. **Check it (G1)** until `processingStatus` is `succeeded`.

A video on YouTube is one kind of post. A **Short** is not a separate call: a video that is square or vertical and up to 3 minutes long becomes a Short by itself. There is no Short flag in the API.

### U1. Start the upload
```http
POST https://www.googleapis.com/upload/youtube/v3/videos?uploadType=resumable&part=snippet,status
Authorization: Bearer <access_token>
Content-Type: application/json; charset=UTF-8
X-Upload-Content-Length: <file size in bytes>
X-Upload-Content-Type: video/mp4
```
`part` lists the parts of the body you send. `notifySubscribers=false` (query, default `true`) stops the new-video notification.

**Request**
```jsonc
{
  "snippet": {
    "title": "My video",                 // up to 100 characters; no < or >. Left out: "unknown"
    "description": "About the video",    // up to 5,000 characters; no < or >
    "tags": ["demo", "how to"],          // 500 characters in all; a tag over 100 characters or a duplicate is dropped
    "categoryId": "22",                  // category number; left out: the default category
    "defaultLanguage": "en",             // language of title and description
    "defaultAudioLanguage": "en"         // language spoken in the video
  },
  "status": {
    "privacyStatus": "private",          // private, unlisted or public. Left out: public. Always send it
    "publishAt": "2026-12-25T09:00:00Z", // go public at this time; only with private (a past time publishes now)
    "selfDeclaredMadeForKids": false,    // true if the video is made for children
    "containsSyntheticMedia": false,     // true if it has realistic AI-made or altered content
    "license": "youtube",                // youtube or creativeCommon
    "embeddable": true,                  // may other sites embed it
    "publicStatsViewable": true          // show view counts publicly
  },
  "recordingDetails": {
    "recordingDate": "2026-12-01T00:00:00.000Z" // when it was recorded
  }
}
```
Nothing in the body is required by Google. We send at least `title` and `privacyStatus`. `part` may also name `localizations`, `brandPartner` and `paidProductPlacementDetails` if you send them; set `hasPaidProductPlacement` explicitly when you do.

**Response** `200`, no body
```http
Location: <upload url>
```

### U2. Send the file
```http
PUT <upload url>
Authorization: Bearer <access_token>
Content-Length: <file size in bytes>
Content-Type: video/mp4
```
**Request:** the video file. **Response** `201`
```json
{ "id": "<video_id>", "status": { "uploadStatus": "uploaded", "privacyStatus": "private" } }
```
One request is enough for any size; Google says to avoid cutting the file in pieces. If you do, each piece (except the last) must be a multiple of 256 KB and carry `Content-Range: bytes <first>-<last>/<total>`. Pieces answer `308`; the last one answers `201`.

### U2b. If the upload was interrupted
A dropped connection, or `500`, `502`, `503`, `504`, is retried after a wait that grows each time. Other `4xx` errors are final. First ask how much arrived:
```http
PUT <upload url>
Content-Length: 0
Content-Range: bytes */<file size>
```
**Response** `308`, with `Range: bytes=0-<last byte received>` (no `Range` header: nothing arrived). If the upload had already finished, the original `201` is returned again. Then send the rest:
```http
PUT <upload url>
Content-Length: <bytes left>
Content-Range: bytes <last byte + 1>-<file size - 1>/<file size>
```
An upload address that has expired answers `404`: start again from U1.

### U3. Set the cover picture
```http
POST https://www.googleapis.com/upload/youtube/v3/thumbnails/set?videoId=<video_id>
Authorization: Bearer <access_token>
Content-Type: image/jpeg
```
**Request:** the image file (`image/jpeg` or `image/png`), no JSON body. **Response** `200`
```json
{ "kind": "youtube#thumbnailSetResponse", "items": [ { "default": { "url": "https://i.ytimg.com/vi/<video_id>/default.jpg" } } ] }
```
Call it after the video is processed (G1), or the cover may not apply. At most 50 MB (2 MB for videos in the "Movies" category). Too many in a day: `uploadRateLimitExceeded`.

---

## Change a video
```http
PUT https://www.googleapis.com/youtube/v3/videos?part=snippet,status
Authorization: Bearer <access_token>
Content-Type: application/json
```
**Request**
```jsonc
{
  "id": "<video_id>",                       // required
  "snippet": {
    "title": "New title",                   // required whenever snippet is sent
    "categoryId": "22",                     // required whenever snippet is sent
    "description": "Send it again",         // anything left out of a sent part is CLEARED
    "tags": ["demo"]                        // same: send the current tags or they are removed
  },
  "status": { "privacyStatus": "public" }   // changes who can see it
}
```
**Response** `200`: the video, as in G1. Every part you send must also be in `part`. A part you send replaces the old one: left out `description` and `tags` are emptied, and `embeddable`, `publicStatsViewable` and `license` return to their defaults. So read the video first (G1) and send back what should stay. `publishAt` needs `privacyStatus` `private` in the same request. The title cannot be changed during a title test.

## List the channel's videos
Two calls, 1 quota unit each. First the id of the channel's "uploads" list (it does not change; we can keep it):
```http
GET https://www.googleapis.com/youtube/v3/channels?part=contentDetails&mine=true
Authorization: Bearer <access_token>
```
**Response** `200`: `items[0].contentDetails.relatedPlaylists.uploads` is the uploads list id. Then its items, newest first:
```http
GET https://www.googleapis.com/youtube/v3/playlistItems?part=snippet,status&playlistId=<uploads list id>&maxResults=25&pageToken=<token>
Authorization: Bearer <access_token>
```
**Response** `200`: `items` (each with `snippet.title`, `snippet.description`, `snippet.resourceId.videoId`, `snippet.publishedAt`, `status.privacyStatus`), `nextPageToken`, `pageInfo`. `maxResults` is 1 to 50. (`search.list` also lists videos but costs 100 units.) Not run by us: that the owner sees their private videos in this list is to be confirmed.

## G1. Get a video
```http
GET https://www.googleapis.com/youtube/v3/videos?part=snippet,status,processingDetails&id=<video_id>
Authorization: Bearer <access_token>
```
**Response** `200`
```json
{
  "items": [ {
    "id": "<video_id>",
    "snippet": { "title": "My video", "description": "About the video" },
    "status": { "uploadStatus": "processed", "privacyStatus": "private" },
    "processingDetails": { "processingStatus": "succeeded" }
  } ]
}
```
| Field | Values |
|---|---|
| `status.uploadStatus` | `uploaded`, `processed`, `failed`, `rejected`, `deleted` |
| `status.failureReason` (failed) | `conversion`, `invalidFile`, `emptyFile`, `tooSmall`, `codec`, `uploadAborted` |
| `status.rejectionReason` (rejected) | `copyright`, `inappropriate`, `duplicate`, `termsOfUse`, `length`, `claim`, `trademark`, `legal`, `uploaderAccountSuspended`, `uploaderAccountClosed` |
| `processingDetails.processingStatus` | `processing`, `succeeded`, `failed`, `terminated` |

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
| File | 256 GB or 12 hours, whichever is less |
| Length | 15 minutes unless the channel is verified |
| Cover | JPEG or PNG, 50 MB |
| Uploads | 100 per day and 100 per minute per Google project, shared by every user of the app; 1 quota unit each |
| Other calls | 10,000 quota units a day per project; update 50, delete 50, cover 50, get 1. Resets at midnight Pacific time |
| App in "Testing" | Sign-in expires after 7 days |
| Unverified app | 100 users in total. Its uploads are **not** forced private since 2026-11-02 |
| Duplicates | No protection: resume the same upload address, do not start again |

## Open points
- **Upload address lifetime:** Google says "finite" and gives no number.
- **Cover needs a verified channel:** older notes say so; the current page does not.
- **Per-channel uploads a day:** the help pages say there is a limit and give no number.
- **Not run by us:** nothing here has been run against a real channel.

---

## Use cases: what we call

```text
CONNECT ACCOUNT
  S1 auth -> S2 token -> S4 channels

BEFORE ANY CALL, if the access token has expired
  S3 token (refresh)

A) UPLOAD A VIDEO (or a Short)
  U1 POST videos?uploadType=resumable -> U2 PUT file
  (interrupted: U2b status -> PUT the rest)

B) UPLOAD WITH COVER
  U1 -> U2 -> G1 until processed -> U3 POST thumbnails/set

C) CHANGE A VIDEO
  G1 read -> PUT videos (send back what should stay)

D) LIST AND GET VIDEOS
  GET channels?part=contentDetails -> GET playlistItems (page by page)
  GET videos?id=

E) DELETE A VIDEO
  DELETE videos?id=
```
