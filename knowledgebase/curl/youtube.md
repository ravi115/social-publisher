# YouTube Data API v3: publishing reference

Design reference for the YouTube side of social-publisher: users sign in with OAuth, the service stores their tokens encrypted and uploads their content to their own channel.

**Verified against official Google pages read on 2026-12-15.** Nothing here has been run against a live Google project. Response bodies are **illustrative**: field names come from the resource definitions, values are made up.

> [!IMPORTANT]
> This repository is public. Keep real client IDs, secrets, API keys and tokens out of it. YouTube policy (III.D) also forbids embedding API credentials in open-source projects.

## Contents

- [Key facts](#key-facts)
- [1. Official documentation](#1-official-documentation)
- [2. Credentials and authentication](#2-credentials-and-authentication)
- [3. API summary](#3-api-summary)
- [4. API reference](#4-api-reference)
- [5. Input limits](#5-input-limits)
- [6. Errors, quotas, retry and resume](#6-errors-quotas-retry-and-resume)
- [7. Concerns and design implications](#7-concerns-and-design-implications)
- [8. Conflicts and gaps in the official docs](#8-conflicts-and-gaps-in-the-official-docs)

## Key facts

| Topic | Fact |
|---|---|
| Upload style | **File push.** The client sends the bytes to YouTube. `videos.insert` has no "fetch from this URL" field. |
| Upload protocol | Resumable: `POST` metadata, get a session URI, `PUT` bytes, `201` returns the video. |
| Max file | 256 GiB at the API. Channels without verification are limited to 15 minutes. |
| Default privacy | **`public`** if `status.privacyStatus` is omitted. Always send it. |
| Unverified API project | Since **2026-11-02**, API uploads are **no longer forced to private** (see the note below). |
| Upload quota | Separate bucket: **100 uploads/day** and 100/minute per Google Cloud project, shared by all users. |
| Other calls | 10,000 units/day per project. Reset at midnight Pacific Time. |
| Shorts | No API flag. Square or vertical video up to 3 minutes is classified as a Short. |
| Community posts | A `posts` resource exists but is a **pilot for select approved projects only**. |

> [!NOTE]
> **Unverified projects, confirmed.** The [revision history](https://developers.google.com/youtube/data/revision_history) entry of November 2, 2026 says uploads through `videos.insert` from unverified API projects are no longer restricted to private, reversing the July 28, 2020 policy. The [video resource](https://developers.google.com/youtube/data/reference/rest/v3/videos) and the [audits guide](https://developers.google.com/youtube/data/guides/quota_and_compliance_audits) say the same. Some accounts may still default to private because of creator settings. One Help Center page still describes the old lock; see [section 8](#8-conflicts-and-gaps-in-the-official-docs).
>
> This is separate from **OAuth app verification** by Google (consent screen, sensitive scopes), which still applies.

---

## 1. Official documentation

All read on **2026-12-15**.

<details open>
<summary><b>YouTube Data API</b></summary>

| Page | Link |
|---|---|
| Revision history | https://developers.google.com/youtube/data/revision_history |
| Getting started | https://developers.google.com/youtube/data/getting-started |
| Authentication guide | https://developers.google.com/youtube/data/guides/authentication |
| Upload a video (Python guide) | https://developers.google.com/youtube/data/guides/uploading_a_video |
| Resumable uploads | https://developers.google.com/youtube/data/guides/using_resumable_upload_protocol |
| Quota costs | https://developers.google.com/youtube/data/determine_quota_cost |
| Quota and compliance audits | https://developers.google.com/youtube/data/guides/quota_and_compliance_audits |
| Errors | https://developers.google.com/youtube/data/reference/rest/v3/errors |
| Video resource | https://developers.google.com/youtube/data/reference/rest/v3/videos |
| videos.insert / list / update / delete | https://developers.google.com/youtube/data/reference/rest/v3/videos/insert , [list](https://developers.google.com/youtube/data/reference/rest/v3/videos/list) , [update](https://developers.google.com/youtube/data/reference/rest/v3/videos/update) , [delete](https://developers.google.com/youtube/data/reference/rest/v3/videos/delete) |
| Channel resource, channels.list | [resource](https://developers.google.com/youtube/data/reference/rest/v3/channels) , [list](https://developers.google.com/youtube/data/reference/rest/v3/channels/list) |
| Thumbnails | [resource](https://developers.google.com/youtube/data/reference/rest/v3/thumbnails) , [set](https://developers.google.com/youtube/data/reference/rest/v3/thumbnails/set) |
| Captions | [resource](https://developers.google.com/youtube/data/reference/rest/v3/captions) , [insert](https://developers.google.com/youtube/data/reference/rest/v3/captions/insert) |
| Playlists | [resource](https://developers.google.com/youtube/data/reference/rest/v3/playlists) , [list](https://developers.google.com/youtube/data/reference/rest/v3/playlists/list) , [insert](https://developers.google.com/youtube/data/reference/rest/v3/playlists/insert) , [update](https://developers.google.com/youtube/data/reference/rest/v3/playlists/update) , [delete](https://developers.google.com/youtube/data/reference/rest/v3/playlists/delete) |
| Playlist items | [resource](https://developers.google.com/youtube/data/reference/rest/v3/playlistItems) , [list](https://developers.google.com/youtube/data/reference/rest/v3/playlistItems/list) , [insert](https://developers.google.com/youtube/data/reference/rest/v3/playlistItems/insert) , [update](https://developers.google.com/youtube/data/reference/rest/v3/playlistItems/update) , [delete](https://developers.google.com/youtube/data/reference/rest/v3/playlistItems/delete) |
| Video categories | [resource](https://developers.google.com/youtube/data/reference/rest/v3/videoCategories) , [list](https://developers.google.com/youtube/data/reference/rest/v3/videoCategories/list) |
| Posts (pilot) | https://developers.google.com/youtube/data/reference/rest/v3/posts |
| Discovery document (machine-readable) | https://www.googleapis.com/discovery/v1/apis/youtube/v3/rest |
| API Services Terms of Service | https://developers.google.com/youtube/terms/api-services-terms-of-service |
| Developer Policies | https://developers.google.com/youtube/terms/developer-policies |
| Required Minimum Functionality | https://developers.google.com/youtube/terms/required-minimum-functionality |

</details>

<details>
<summary><b>Google Identity, Cloud Console and Help Center</b></summary>

| Page | Link |
|---|---|
| OAuth 2.0 for web server apps | https://developers.google.com/identity/protocols/oauth2/web-server |
| OAuth 2.0 overview (refresh token expiry) | https://developers.google.com/identity/protocols/oauth2 |
| Scope list | https://developers.google.com/identity/protocols/oauth2/scopes |
| Sensitive scope verification | https://developers.google.com/identity/protocols/oauth2/production-readiness/sensitive-scope-verification |
| OpenID Connect | https://developers.google.com/identity/openid-connect/openid-connect |
| OpenID discovery document | https://accounts.google.com/.well-known/openid-configuration |
| OAuth2 API discovery (tokeninfo) | https://www.googleapis.com/discovery/v1/apis/oauth2/v2/rest |
| Configure the consent screen | https://developers.google.com/workspace/guides/configure-oauth-consent |
| Create credentials | https://developers.google.com/workspace/guides/create-credentials |
| Manage OAuth clients | https://support.google.com/cloud/answer/15549257 |
| App audience and test users | https://support.google.com/cloud/answer/15549945 |
| OAuth app verification | https://support.google.com/cloud/answer/13463073 |
| Unverified apps | https://support.google.com/cloud/answer/7454865 |
| Three-minute Shorts | https://support.google.com/youtube/answer/15424877 |
| Getting started with Shorts | https://support.google.com/youtube/answer/10059070 |
| Videos longer than 15 minutes | https://support.google.com/youtube/answer/71673 |
| Upload videos | https://support.google.com/youtube/answer/57407 |
| Supported file formats | https://support.google.com/youtube/troubleshooter/2888402 |
| Custom thumbnails | https://support.google.com/youtube/answer/72431 |
| Caption file formats | https://support.google.com/youtube/answer/2734698 |
| Videos locked as private | https://support.google.com/youtube/answer/7300965 |
| Community posts (web UI) | https://support.google.com/youtube/answer/7124474 |
| Multipart wire format (Google Drive guide, used only as the format example) | https://developers.google.com/workspace/drive/api/guides/manage-uploads |

</details>

---

## 2. Credentials and authentication

### 2.1 One-time project setup (the operator of the deployment)

1. Sign in to the [Google Cloud console](https://console.cloud.google.com/) and **create a project**. Policy requires exactly one API project per API client, so each fork or deployment creates its own.
2. Open **API Library**, find **YouTube Data API v3**, click **Enable**.
3. Open **Google Auth platform** and click **Get Started**. Enter app name, user support email, audience (**External** for any Google user) and a contact email, then accept the Google API Services User Data Policy.
4. **Branding:** add home page URL, privacy policy URL, terms URL and authorized domain.
5. **Data Access > Add or Remove Scopes:** add exactly the scopes your code requests (table in 2.2).
6. **Audience > Test users:** add up to **100** Google accounts while the publishing status is **Testing**.
7. **Clients > Create Client > Web application.** Under **Authorized redirect URIs** add:
   ```text
   https://your-domain.example/social-publisher/callback/youtube
   ```
8. Copy the **client ID** and **client secret** immediately. The secret is shown only at creation. Store both in your secret manager or environment (`YOUTUBE_CLIENT_ID`, `YOUTUBE_CLIENT_SECRET`).
9. Optional: **Credentials > Create credentials > API key** for public reads only (for example `videoCategories.list`). Restrict it.

**Redirect URI rules:** HTTPS (Google exempts localhost, this app does not use it); no raw IP; public-suffix TLD; no userinfo, fragment, wildcard or path traversal; exact match including scheme, case and trailing slash. Console changes can take from 5 minutes to a few hours.

> [!WARNING]
> OAuth clients unused for **six months are deleted automatically** (email 30 days before; restorable for 30 days). An API project inactive for **90 days** may have its quota or credentials curtailed.

### 2.2 Scopes

| Scope (`https://www.googleapis.com/auth/...`) | Google's description | Covers |
|---|---|---|
| `youtube.upload` | Manage your YouTube videos | `videos.insert`, `thumbnails.set` |
| `youtube.readonly` | View your YouTube account | `channels.list`, `videos.list`, `playlists.list`, `playlistItems.list` |
| `youtube.force-ssl` | See, edit, and permanently delete videos, ratings, comments and captions | Everything in this file, including `captions.insert`, `videos.update/delete`, playlist writes |
| `youtube` | Manage your YouTube account | Everything here **except** `captions.insert` |

> [!CAUTION]
> `youtube.upload` + `youtube.readonly` (what this repo requests today) **cannot** update or delete a video, write playlists, or add captions. Those need `youtube.force-ssl` (or `youtube` for non-caption calls). Policy says not to request a scope before the feature that needs it ships, so plan for re-consent when you add scopes.

Google shows each scope's sensitivity category in the console; the YouTube docs do not list it per scope. The verification guide uses "deleting a YouTube video" as an example of a sensitive scope, so plan for sensitive-scope verification.

### 2.3 Testing, verification, audit

| Stage | What it means |
|---|---|
| **Testing** status | Up to 100 listed test users; a warning screen; **authorization and refresh token expire after 7 days**. |
| **In production, unverified** | "Unverified app" screen; **100 new users total** over the project's lifetime, not resettable. |
| **Brand verification** | Needed to show app name and logo. Domain ownership verified in Search Console; public home page; privacy policy on the same domain. |
| **Sensitive scope verification** | Brand requirements plus a justification per scope and a demo video. Google says it can take up to 10 days; another Google page warns it can take months depending on the data. |
| **YouTube API compliance audit** | Separate from the above. **Required only to raise quota** beyond the defaults. Not required to publish public or unlisted videos. Form: "YouTube API Services - Audit and Quota Extension Form", linked from the audits guide. YouTube also runs periodic audits. |
| **Re-verification** | New redirect URIs, JavaScript origins, scopes or product name after verification can require it again. |

Exceptions to verification: personal use with a few users you know, testing/staging projects, internal apps in one Workspace organization, and "Personal" audience mode (only the creator's account).

### 2.4 Flow

```mermaid
sequenceDiagram
    autonumber
    actor U as User
    participant S as social-publisher
    participant G as Google OAuth
    participant Y as YouTube API
    U->>S: Connect YouTube
    S->>G: Redirect with client_id, scope, state, access_type=offline
    U->>G: Sign in, pick channel, consent
    G->>S: GET /callback/youtube?code&state
    S->>G: POST /token (code)
    G->>S: access_token, refresh_token, scope
    S->>Y: GET channels?mine=true
    S->>S: Encrypt and store tokens
    U->>S: Publish video
    S->>Y: POST videos?uploadType=resumable (metadata)
    Y->>S: 200 + Location (session URI)
    loop chunks, or one PUT
        S->>Y: PUT session URI (bytes)
        Y->>S: 308 + Range, finally 201 + video
    end
    loop until processingStatus is not processing
        S->>Y: GET videos?part=status,processingDetails
    end
    opt extras
        S->>Y: thumbnails.set, captions.insert, playlistItems.insert
    end
```

### 2.5 Set these first

Needs `curl`, `jq` and `openssl`. Run the blocks in one shell session, in order.

```bash
export CLIENT_ID="YOUR_CLIENT_ID.apps.googleusercontent.com"
export CLIENT_SECRET="YOUR_CLIENT_SECRET"
export API_KEY="YOUR_API_KEY"
export REDIRECT_URI="https://your-domain.example/social-publisher/callback/youtube"
export SCOPES="https://www.googleapis.com/auth/youtube.force-ssl"

export API="https://youtube.googleapis.com/youtube/v3"
export UPLOAD="https://www.googleapis.com/upload/youtube/v3"

export VIDEO_FILE="./video.mp4"
export VIDEO_MIME="video/mp4"
export THUMB_FILE="./thumb.jpg"
export CAPTION_FILE="./captions.srt"
```

`youtube.force-ssl` is used here so that every command below works with one token. In the product, request the narrowest set you actually use.

### 2.6 Authorize (browser step)

| | |
|---|---|
| Method | `GET` (browser redirect) |
| URL | `https://accounts.google.com/o/oauth2/v2/auth` |
| Headers | none |
| Query params | `client_id`*, `redirect_uri`*, `response_type=code`*, `scope`* (space-delimited), `access_type` (`online` default, `offline` for a refresh token), `state` (CSRF), `include_granted_scopes`, `prompt` (`none`, `consent`, `select_account`), `login_hint`, `enable_granular_consent` |
| Request | none |
| Response | Redirect to `redirect_uri?code=...&state=...` or `?error=access_denied` |
| What it does | Gets the user's consent |
| Doc | [web-server](https://developers.google.com/identity/protocols/oauth2/web-server) |

```bash
export STATE="$(openssl rand -hex 16)"
enc() { jq -rn --arg v "$1" '$v|@uri'; }
echo "https://accounts.google.com/o/oauth2/v2/auth?client_id=$(enc "$CLIENT_ID")&redirect_uri=$(enc "$REDIRECT_URI")&response_type=code&scope=$(enc "$SCOPES")&access_type=offline&prompt=consent&state=$STATE"
```

Open the URL. On the callback, check that `state` matches, then copy `code` (URL-decode it, for example `%2F` becomes `/`). Redirect away from the callback URL so the code does not leak through `Referer`.

> [!IMPORTANT]
> The user can grant **only some** scopes. Compare the returned `scope` string with what you need before storing the connection.

---

## 3. API summary

`{API}` = `https://youtube.googleapis.com/youtube/v3`, `{UPLOAD}` = `https://www.googleapis.com/upload/youtube/v3`. "Scope" shows the narrowest choice.

| Method | API (URL) | What it does | Scope | Quota cost |
|---|---|---|---|---|
| `GET` | `https://accounts.google.com/o/oauth2/v2/auth` | Consent | n/a | none listed |
| `POST` | `https://oauth2.googleapis.com/token` | Code exchange, refresh | n/a | none listed |
| `POST` | `https://oauth2.googleapis.com/revoke` | Revoke | n/a | none listed |
| `POST` | `https://www.googleapis.com/oauth2/v2/tokeninfo` | Token info | n/a | none listed |
| `GET` | `{API}/channels` | Who is connected | `youtube.readonly` | 1 |
| `GET` | `{API}/videoCategories` | Category IDs | API key | 1 |
| `POST` | `{UPLOAD}/videos?uploadType=resumable` | Start upload | `youtube.upload` | **1 upload** (100/day bucket) |
| `PUT` | session URI | Send, query, resume | `youtube.upload` | not listed separately |
| `GET` | `{API}/videos` | Processing and status | `youtube.readonly` | 1 |
| `PUT` | `{API}/videos` | Update metadata, schedule | `youtube.force-ssl` | 50 |
| `DELETE` | `{API}/videos` | Delete | `youtube.force-ssl` | 50 |
| `POST` | `{UPLOAD}/thumbnails/set` | Custom thumbnail | `youtube.upload` | 50 |
| `POST` | `{UPLOAD}/captions` | Caption track | `youtube.force-ssl` | **400** |
| `GET` | `{API}/playlists` | List playlists | `youtube.readonly` | 1 |
| `POST` | `{API}/playlists` | Create playlist | `youtube.force-ssl` | 50 |
| `PUT` | `{API}/playlists` | Update playlist | `youtube.force-ssl` | 50 |
| `DELETE` | `{API}/playlists` | Delete playlist | `youtube.force-ssl` | 50 |
| `GET` | `{API}/playlistItems` | List items | `youtube.readonly` | 1 |
| `POST` | `{API}/playlistItems` | Add video to playlist | `youtube.force-ssl` | 50 |
| `PUT` | `{API}/playlistItems` | Reorder, note | `youtube.force-ssl` | 50 |
| `DELETE` | `{API}/playlistItems` | Remove from playlist | `youtube.force-ssl` | 50 |

---

## 4. API reference

### 4.1 Exchange the code

| | |
|---|---|
| Method | `POST` |
| URL | `https://oauth2.googleapis.com/token` |
| Headers | `Content-Type: application/x-www-form-urlencoded` (optional `DPoP`) |
| Query params | none |
| Request | Form: `client_id`, `client_secret`, `code`, `grant_type=authorization_code`, `redirect_uri` |
| Response | JSON: `access_token`, `expires_in`, `refresh_token` (only with `access_type=offline`), `refresh_token_expires_in` (only for time-limited access), `scope`, `token_type` = `Bearer` |
| What it does | Turns the one-time code into tokens |
| Doc | [web-server](https://developers.google.com/identity/protocols/oauth2/web-server) |

```text
client_id=YOUR_CLIENT_ID&client_secret=YOUR_CLIENT_SECRET&code=AUTH_CODE
&grant_type=authorization_code&redirect_uri=https%3A%2F%2Fyour-domain.example%2Fsocial-publisher%2Fcallback%2Fyoutube
```

```json
{
  "access_token": "ACCESS_TOKEN_PLACEHOLDER",
  "expires_in": 3920,
  "refresh_token": "REFRESH_TOKEN_PLACEHOLDER",
  "scope": "https://www.googleapis.com/auth/youtube.force-ssl",
  "token_type": "Bearer"
}
```

```bash
AUTH_CODE="PASTE_CODE_HERE"
TOKENS="$(curl -sS https://oauth2.googleapis.com/token \
  --data-urlencode "client_id=$CLIENT_ID" \
  --data-urlencode "client_secret=$CLIENT_SECRET" \
  --data-urlencode "code=$AUTH_CODE" \
  --data-urlencode "redirect_uri=$REDIRECT_URI" \
  --data-urlencode "grant_type=authorization_code")"
export ACCESS_TOKEN="$(jq -r .access_token <<<"$TOKENS")"
export REFRESH_TOKEN="$(jq -r .refresh_token <<<"$TOKENS")"
jq '{expires_in, scope, token_type}' <<<"$TOKENS"
```

Ignore unknown response fields. PKCE is not mentioned on the web-server page; Google's OpenID discovery document lists `S256` and `plain`. DPoP (binding the refresh token to a private key) is optional and recommended.

### 4.2 Refresh the access token

| | |
|---|---|
| Method | `POST` |
| URL | `https://oauth2.googleapis.com/token` |
| Headers | `Content-Type: application/x-www-form-urlencoded` |
| Query params | none |
| Request | Form: `client_id`, `client_secret`, `refresh_token`, `grant_type=refresh_token` |
| Response | `access_token`, `expires_in`, `scope`, `token_type`. The documented sample has no new `refresh_token`: keep the old one. |
| What it does | New access token without the user |
| Doc | [web-server](https://developers.google.com/identity/protocols/oauth2/web-server) |

```text
client_id=YOUR_CLIENT_ID&client_secret=YOUR_CLIENT_SECRET&refresh_token=REFRESH_TOKEN&grant_type=refresh_token
```

```json
{
  "access_token": "NEW_ACCESS_TOKEN_PLACEHOLDER",
  "expires_in": 3920,
  "scope": "https://www.googleapis.com/auth/youtube.force-ssl",
  "token_type": "Bearer"
}
```

```bash
export ACCESS_TOKEN="$(curl -sS https://oauth2.googleapis.com/token \
  --data-urlencode "client_id=$CLIENT_ID" \
  --data-urlencode "client_secret=$CLIENT_SECRET" \
  --data-urlencode "refresh_token=$REFRESH_TOKEN" \
  --data-urlencode "grant_type=refresh_token" | jq -r .access_token)"
```

**A refresh token stops working when:** the user revokes access; it is unused for six months; the account exceeds the live refresh token limit (**100 per Google Account per client ID**, oldest invalidated silently); time-limited access ends; a Workspace admin restricts the scopes; or the project is in Testing (7 days). The error is `invalid_grant`: mark the connection as "reconnect needed".

### 4.3 Revoke

| | |
|---|---|
| Method | `POST` |
| URL | `https://oauth2.googleapis.com/revoke` |
| Headers | `Content-Type: application/x-www-form-urlencoded` |
| Query params | `token` (the docs' REST example puts it in the query; their code samples also send it in the body) |
| Request | `token` = access or refresh token |
| Response | `200` on success, `400` with an error code otherwise |
| What it does | Removes **all** scopes the user granted to the project; revoking an access token also revokes its refresh token |
| Doc | [web-server](https://developers.google.com/identity/protocols/oauth2/web-server) |

```text
token=REFRESH_OR_ACCESS_TOKEN
```

```text
HTTP/1.1 200 OK
```

```bash
# Destructive: run this last.
curl -sS -i -X POST https://oauth2.googleapis.com/revoke \
  -H "Content-Type: application/x-www-form-urlencoded" \
  --data-urlencode "token=$REFRESH_TOKEN"
```

Revocation can take some time to take full effect. Policy: on user request, revoke immediately and delete stored data within **7 calendar days**.

### 4.4 Token info

| | |
|---|---|
| Method | `POST` |
| URL | `https://www.googleapis.com/oauth2/v2/tokeninfo` |
| Headers | none required |
| Query params | `access_token` (or `id_token`) |
| Request | empty |
| Response | `audience`, `issued_to`, `user_id`, `scope`, `expires_in`; `email` and `verified_email` only with the email scope |
| What it does | Shows what a token is good for |
| Doc | [OAuth2 API discovery document](https://www.googleapis.com/discovery/v1/apis/oauth2/v2/rest) |

```text
access_token=ACCESS_TOKEN
```

```json
{
  "audience": "YOUR_CLIENT_ID.apps.googleusercontent.com",
  "issued_to": "YOUR_CLIENT_ID.apps.googleusercontent.com",
  "scope": "https://www.googleapis.com/auth/youtube.force-ssl",
  "expires_in": 3500
}
```

```bash
curl -sS -X POST -d "" "https://www.googleapis.com/oauth2/v2/tokeninfo?access_token=$ACCESS_TOKEN" | jq
```

This endpoint appears in the discovery document only, not in a prose guide. Use it for debugging; to know whether a connection still works, refresh the token.

### 4.5 channels.list

| | |
|---|---|
| Method | `GET` |
| URL | `{API}/channels` |
| Headers | `Authorization: Bearer $ACCESS_TOKEN` |
| Query params | `part`* (`snippet`, `contentDetails`, `status`, `statistics`, ...); exactly one of `mine`, `id`, `forHandle`, `forUsername`, `managedByMe`; `maxResults` (0-50, default 5), `pageToken`, `hl` |
| Request | empty body |
| Response | `youtube#channelListResponse` with `items[]` |
| What it does | Identifies the connected channel, its uploads playlist and long-upload eligibility |
| Doc | [channels.list](https://developers.google.com/youtube/data/reference/rest/v3/channels/list) |

```text
GET /youtube/v3/channels?part=snippet,contentDetails,status&mine=true
```

```json
{
  "kind": "youtube#channelListResponse",
  "etag": "ETAG",
  "pageInfo": { "totalResults": 1, "resultsPerPage": 5 },
  "items": [
    {
      "kind": "youtube#channel",
      "etag": "ETAG",
      "id": "UC_CHANNEL_ID",
      "snippet": { "title": "Example Channel", "customUrl": "@example" },
      "contentDetails": { "relatedPlaylists": { "likes": "", "uploads": "UU_UPLOADS_ID" } },
      "status": { "privacyStatus": "public", "isLinked": true, "longUploadsStatus": "allowed" }
    }
  ]
}
```

```bash
CHANNEL="$(curl -sS "$API/channels?part=snippet,contentDetails,status&mine=true" \
  -H "Authorization: Bearer $ACCESS_TOKEN")"
jq '.items[0] | {id, title: .snippet.title, longUploads: .status.longUploadsStatus}' <<<"$CHANNEL"
export UPLOADS_PLAYLIST="$(jq -r '.items[0].contentDetails.relatedPlaylists.uploads' <<<"$CHANNEL")"
```

`longUploadsStatus`: `allowed`, `eligible` (verify at youtube.com/verify), `disallowed`, `longUploadsUnspecified`. A Google Account without a channel gets `401 youtubeSignupRequired` on calls that need one; also handle an empty `items`.

### 4.6 videoCategories.list

| | |
|---|---|
| Method | `GET` |
| URL | `{API}/videoCategories` |
| Headers | none (API key is sufficient) |
| Query params | `part=snippet`*; exactly one of `regionCode` or `id`; `hl` (default `en-US`); `key` |
| Request | empty |
| Response | `items[]` with `id`, `snippet.title`, `snippet.assignable`, `snippet.channelId` |
| What it does | Lists category IDs for a region |
| Doc | [videoCategories.list](https://developers.google.com/youtube/data/reference/rest/v3/videoCategories/list) |

```text
GET /youtube/v3/videoCategories?part=snippet&regionCode=US&key=API_KEY
```

```json
{
  "kind": "youtube#videoCategoryListResponse",
  "etag": "ETAG",
  "items": [
    {
      "kind": "youtube#videoCategory",
      "etag": "ETAG",
      "id": "22",
      "snippet": { "title": "People & Blogs", "assignable": true, "channelId": "UCBR8-60-B28hp2BmDPdntcQ" }
    }
  ]
}
```

```bash
curl -sS "$API/videoCategories?part=snippet&regionCode=US&key=$API_KEY" \
  | jq -r '.items[] | select(.snippet.assignable) | "\(.id)\t\(.snippet.title)"'
export CATEGORY_ID="22"
```

### 4.7 videos.insert: start a resumable session

| | |
|---|---|
| Method | `POST` |
| URL | `{UPLOAD}/videos?uploadType=resumable` |
| Headers | `Authorization`, `Content-Type: application/json; charset=UTF-8`, `Content-Length`, `X-Upload-Content-Length` (file bytes), `X-Upload-Content-Type` (`video/*` or `application/octet-stream`), optional `Slug` (fallback title) |
| Query params | `uploadType=resumable`*, `part`* (must list every part in the body), `notifySubscribers` (default **true**), `onBehalfOfContentOwner`, `onBehalfOfContentOwnerChannel` (partners only) |
| Request | A `video` resource: writable parts `snippet`, `status`, `localizations`, `recordingDetails`, `paidProductPlacementDetails`, `brandPartner` |
| Response | `200 OK`, empty body, **`Location`** header = session URI |
| What it does | Declares metadata and file size, reserves an upload |
| Doc | [insert](https://developers.google.com/youtube/data/reference/rest/v3/videos/insert), [resumable](https://developers.google.com/youtube/data/guides/using_resumable_upload_protocol) |

```json
{
  "snippet": {
    "title": "My video title",
    "description": "Description.\n00:00 Intro",
    "tags": ["demo", "social publisher"],
    "categoryId": "22",
    "defaultLanguage": "en",
    "defaultAudioLanguage": "en"
  },
  "status": {
    "privacyStatus": "private",
    "selfDeclaredMadeForKids": false,
    "containsSyntheticMedia": false,
    "embeddable": true,
    "publicStatsViewable": true,
    "license": "youtube"
  },
  "paidProductPlacementDetails": { "hasPaidProductPlacement": false }
}
```

```text
HTTP/1.1 200 OK
Location: https://www.googleapis.com/upload/youtube/v3/videos?uploadType=resumable&upload_id=UPLOAD_ID&part=snippet,status,paidProductPlacementDetails
Content-Length: 0
```

**Scheduling:** to publish later, keep `"privacyStatus": "private"` and add `"publishAt": "2027-01-15T17:00:00Z"` to `status`. A past time publishes immediately.

```bash
export SIZE="$(wc -c < "$VIDEO_FILE" | tr -d ' ')"
METADATA="$(jq -n --arg cat "${CATEGORY_ID:-22}" '{
  snippet: {title: "My video title", description: "Uploaded with curl", tags: ["demo"], categoryId: $cat},
  status: {privacyStatus: "private", selfDeclaredMadeForKids: false, containsSyntheticMedia: false},
  paidProductPlacementDetails: {hasPaidProductPlacement: false}
}')"

export SESSION_URI="$(curl -sS -D - -o start-body.json -X POST \
  "$UPLOAD/videos?uploadType=resumable&part=snippet,status,paidProductPlacementDetails&notifySubscribers=false" \
  -H "Authorization: Bearer $ACCESS_TOKEN" \
  -H "Content-Type: application/json; charset=UTF-8" \
  -H "X-Upload-Content-Length: $SIZE" \
  -H "X-Upload-Content-Type: $VIDEO_MIME" \
  --data-binary "$METADATA" \
  | tr -d '\r' | awk 'tolower($1)=="location:" {print $2}')"
if [ -z "$SESSION_URI" ]; then cat start-body.json; else echo "Session ready"; fi
```

> [!WARNING]
> Treat the session URI as a secret: it identifies an upload in progress. Store it (encrypted) with the file size so an upload can resume after a restart.

### 4.8 Upload the bytes (single request)

| | |
|---|---|
| Method | `PUT` |
| URL | session URI |
| Headers | `Authorization`, `Content-Length` (= `X-Upload-Content-Length`), `Content-Type` (= `X-Upload-Content-Type`) |
| Query params | already inside the session URI |
| Request | raw file bytes |
| Response | `201 Created` + `video` resource |
| What it does | Sends the whole file. **Preferred by Google** over chunks. |
| Doc | [resumable](https://developers.google.com/youtube/data/guides/using_resumable_upload_protocol) |

```text
PUT SESSION_URI
Content-Length: 3000000
Content-Type: video/mp4

<binary bytes>
```

```json
{
  "kind": "youtube#video",
  "etag": "ETAG",
  "id": "VIDEO_ID",
  "snippet": {
    "publishedAt": "2026-12-15T18:00:00Z",
    "channelId": "UC_CHANNEL_ID",
    "title": "My video title",
    "description": "Uploaded with curl",
    "categoryId": "22"
  },
  "status": { "uploadStatus": "uploaded", "privacyStatus": "private", "selfDeclaredMadeForKids": false }
}
```

```bash
export VIDEO_ID="$(curl -sS -X PUT "$SESSION_URI" \
  -H "Authorization: Bearer $ACCESS_TOKEN" \
  -H "Content-Type: $VIDEO_MIME" \
  -T "$VIDEO_FILE" | jq -r .id)"
echo "VIDEO_ID=$VIDEO_ID"
```

`-T` streams the file from disk instead of loading it into memory.

### 4.9 Upload in chunks

| | |
|---|---|
| Method | `PUT` (repeated) |
| URL | session URI |
| Headers | `Authorization`, `Content-Length` (chunk), `Content-Type`, `Content-Range: bytes FIRST-LAST/TOTAL` |
| Query params | none added |
| Request | one contiguous chunk |
| Response | `308 Resume Incomplete` + `Range: bytes=0-N`; last chunk `201 Created` + video |
| What it does | Sends the file in pieces, for progress reporting or unstable networks |
| Doc | [resumable](https://developers.google.com/youtube/data/guides/using_resumable_upload_protocol) |

**Chunk rules:** a multiple of 256 KB (262,144 bytes), except the last; all chunks the same size, except the last; no gaps and no overlap, otherwise none of the bytes are accepted. Bigger chunks are more efficient.

```text
PUT SESSION_URI
Content-Length: 8388608
Content-Range: bytes 0-8388607/20000000
```

```text
HTTP/1.1 308 Resume Incomplete
Content-Length: 0
Range: bytes=0-8388607
```

```bash
# Use a fresh SESSION_URI from 4.7. Alternative to 4.8.
CHUNK=$((8 * 1024 * 1024))   # 32 x 256 KiB
OFFSET=0
while [ "$OFFSET" -lt "$SIZE" ]; do
  tail -c +"$((OFFSET + 1))" "$VIDEO_FILE" | head -c "$CHUNK" > chunk.bin
  LEN="$(wc -c < chunk.bin | tr -d ' ')"
  CODE="$(curl -sS -D headers.txt -o response.json -w '%{http_code}' -X PUT "$SESSION_URI" \
    -H "Authorization: Bearer $ACCESS_TOKEN" \
    -H "Content-Type: $VIDEO_MIME" \
    -H "Content-Range: bytes $OFFSET-$((OFFSET + LEN - 1))/$SIZE" \
    -T chunk.bin)"
  case "$CODE" in
    200|201) export VIDEO_ID="$(jq -r .id response.json)"; echo "Done: $VIDEO_ID"; break ;;
    308)
      LAST="$(tr -d '\r' < headers.txt | awk -F- 'tolower($0) ~ /^range:/ {print $2}')"
      if [ -n "$LAST" ]; then OFFSET=$((LAST + 1)); else OFFSET=0; fi ;;
    *) echo "HTTP $CODE: query the status (4.10) before continuing"; cat response.json; break ;;
  esac
done
rm -f chunk.bin headers.txt response.json
```

Always take the next offset from the server's `Range` header, never from what you sent.

### 4.10 Query upload status

| | |
|---|---|
| Method | `PUT` |
| URL | session URI |
| Headers | `Authorization`, `Content-Length: 0`, `Content-Range: bytes */TOTAL` |
| Query params | none added |
| Request | empty |
| Response | `308` + `Range` (absent if nothing was received), maybe `Retry-After`; or the original final response if the upload already finished; `404` if the session expired |
| What it does | Asks how many bytes YouTube has |
| Doc | [resumable](https://developers.google.com/youtube/data/guides/using_resumable_upload_protocol) |

```text
PUT SESSION_URI
Content-Length: 0
Content-Range: bytes */3000000
```

```text
HTTP/1.1 308 Resume Incomplete
Content-Length: 0
Range: bytes=0-999999
```

```bash
curl -sS -i -X PUT "$SESSION_URI" \
  -H "Authorization: Bearer $ACCESS_TOKEN" \
  -H "Content-Length: 0" \
  -H "Content-Range: bytes */$SIZE"
```

### 4.11 Resume an interrupted upload

| | |
|---|---|
| Method | `PUT` |
| URL | session URI |
| Headers | `Authorization`, `Content-Length` (remaining bytes), `Content-Range: bytes FIRST-LAST/TOTAL` |
| Query params | none added |
| Request | bytes from `last received + 1` to the end |
| Response | `201 Created` + video, or `308` again |
| What it does | Continues without re-sending what arrived |
| Doc | [resumable](https://developers.google.com/youtube/data/guides/using_resumable_upload_protocol) |

```text
PUT SESSION_URI
Content-Length: 2000000
Content-Range: bytes 1000000-2999999/3000000
```

```json
{ "kind": "youtube#video", "id": "VIDEO_ID", "status": { "uploadStatus": "uploaded", "privacyStatus": "private" } }
```

```bash
LAST="$(curl -sS -D - -o /dev/null -X PUT "$SESSION_URI" \
  -H "Authorization: Bearer $ACCESS_TOKEN" \
  -H "Content-Length: 0" \
  -H "Content-Range: bytes */$SIZE" \
  | tr -d '\r' | awk -F- 'tolower($0) ~ /^range:/ {print $2}')"
if [ -n "$LAST" ]; then FIRST=$((LAST + 1)); else FIRST=0; fi
tail -c +"$((FIRST + 1))" "$VIDEO_FILE" > rest.bin
curl -sS -X PUT "$SESSION_URI" \
  -H "Authorization: Bearer $ACCESS_TOKEN" \
  -H "Content-Type: $VIDEO_MIME" \
  -H "Content-Range: bytes $FIRST-$((SIZE - 1))/$SIZE" \
  -T rest.bin | jq
rm -f rest.bin
```

Run this only after the status query returns `308`. If the upload already completed, the query itself returns the video.

### 4.12 Multipart and simple upload

The YouTube upload guides describe **only the resumable protocol**. The [discovery document](https://www.googleapis.com/discovery/v1/apis/youtube/v3/rest) declares `simple` (with `multipart: true`) and `resumable` protocols for `videos.insert`, while the errors page lists `501 notImplemented`: "Direct media-upload requests without prior upload session data aren't handled." Because these disagree, **no multipart command is given for videos**. Build on resumable only.

A metadata-only `videos.insert` fails with `400 badRequest`.

### 4.13 videos.list: processing status

| | |
|---|---|
| Method | `GET` |
| URL | `{API}/videos` |
| Headers | `Authorization` (required for private videos and owner-only parts) |
| Query params | `part`* (`status`, `processingDetails`, `snippet`, `contentDetails`, `suggestions`, `fileDetails`, `statistics`, ...); exactly one of `id` (up to 50), `chart`, `myRating`; `maxResults`/`pageToken` (not with `id`), `hl`, `maxWidth`, `maxHeight`, `regionCode`, `videoCategoryId` |
| Request | empty |
| Response | `youtube#videoListResponse`. Unknown or inaccessible IDs are simply **missing** from `items`. |
| What it does | Tells whether processing succeeded and whether YouTube rejected the video |
| Doc | [videos.list](https://developers.google.com/youtube/data/reference/rest/v3/videos/list) |

```text
GET /youtube/v3/videos?part=status,processingDetails&id=VIDEO_ID
```

```json
{
  "kind": "youtube#videoListResponse",
  "etag": "ETAG",
  "pageInfo": { "totalResults": 1, "resultsPerPage": 1 },
  "items": [
    {
      "kind": "youtube#video",
      "etag": "ETAG",
      "id": "VIDEO_ID",
      "status": { "uploadStatus": "uploaded", "privacyStatus": "private", "madeForKids": false },
      "processingDetails": {
        "processingStatus": "processing",
        "processingProgress": { "partsTotal": "1000", "partsProcessed": "250", "timeLeftMs": "42000" }
      }
    }
  ]
}
```

```bash
for attempt in $(seq 1 60); do
  R="$(curl -sS "$API/videos?part=status,processingDetails&id=$VIDEO_ID" -H "Authorization: Bearer $ACCESS_TOKEN")"
  P="$(jq -r '.items[0].processingDetails.processingStatus // "missing"' <<<"$R")"
  echo "attempt $attempt: $P"
  [ "$P" != "processing" ] && break
  sleep 15
done
jq '.items[0].status' <<<"$R"
```

| Field | Values |
|---|---|
| `status.uploadStatus` | `uploaded`, `processed`, `failed`, `rejected`, `deleted` |
| `status.failureReason` | `conversion`, `invalidFile`, `emptyFile`, `tooSmall`, `codec`, `uploadAborted` |
| `status.rejectionReason` | `copyright`, `inappropriate`, `duplicate`, `termsOfUse`, `uploaderAccountSuspended`, `length`, `claim`, `uploaderAccountClosed`, `trademark`, `legal` |
| `processingStatus` | `processing`, `succeeded`, `failed`, `terminated` |
| `processingFailureReason` | `uploadFailed`, `transcodeFailed`, `streamingFailed`, `other` |

The docs give no recommended polling interval; 15 s above is our choice. Progress percentage can go backwards because `partsTotal` is an estimate.

### 4.14 videos.update (also schedules)

| | |
|---|---|
| Method | `PUT` |
| URL | `{API}/videos` |
| Headers | `Authorization`, `Content-Type: application/json` |
| Query params | `part`* (every part in the body), `onBehalfOfContentOwner` |
| Request | `video` resource with `id`*. Updating `snippet` requires `snippet.title` and `snippet.categoryId`. |
| Response | updated `video` resource |
| What it does | Changes metadata, privacy, schedule |
| Doc | [videos.update](https://developers.google.com/youtube/data/reference/rest/v3/videos/update) |

> [!CAUTION]
> Update **replaces** each part you send. Omitted `description` and `tags` are cleared, `defaultAudioLanguage` resets to `en-US`, `embeddable` and `publicStatsViewable` reset to `false`, `license` resets to `youtube`. **Preserved** if omitted: `privacyStatus`, `selfDeclaredMadeForKids`, `containsSyntheticMedia`, `defaultLanguage`, `recordingDate`. Read first, then write.

```json
{
  "id": "VIDEO_ID",
  "snippet": { "title": "New title", "description": "New description", "tags": ["demo"], "categoryId": "22" },
  "status": {
    "privacyStatus": "private",
    "publishAt": "2027-01-15T17:00:00Z",
    "embeddable": true,
    "publicStatsViewable": true,
    "license": "youtube"
  }
}
```

```json
{
  "kind": "youtube#video",
  "etag": "ETAG",
  "id": "VIDEO_ID",
  "snippet": { "title": "New title", "description": "New description", "tags": ["demo"], "categoryId": "22" },
  "status": { "uploadStatus": "processed", "privacyStatus": "private", "publishAt": "2027-01-15T17:00:00Z" }
}
```

```bash
export PUBLISH_AT="2027-01-15T17:00:00Z"
jq -n --arg id "$VIDEO_ID" --arg at "$PUBLISH_AT" '{
  id: $id,
  snippet: {title: "New title", description: "New description", tags: ["demo"], categoryId: "22"},
  status: {privacyStatus: "private", publishAt: $at, embeddable: true, publicStatsViewable: true, license: "youtube"}
}' | curl -sS -X PUT "$API/videos?part=snippet,status" \
  -H "Authorization: Bearer $ACCESS_TOKEN" \
  -H "Content-Type: application/json" \
  --data-binary @- | jq
```

**`publishAt` rules:** only while the video is `private` and has never been published; on update you must send `privacyStatus: private` even if already private; a past time publishes immediately; bad values give `400 invalidPublishAt`. Forced-private or members-only videos need the current `privacyStatus` sent or return `403 forbiddenPrivacySetting`. Title changes are blocked during a title Test & Compare experiment.

### 4.15 videos.delete

| | |
|---|---|
| Method | `DELETE` |
| URL | `{API}/videos` |
| Headers | `Authorization` |
| Query params | `id`*, `onBehalfOfContentOwner` |
| Request | empty |
| Response | `204 No Content` |
| What it does | Permanently deletes the video |
| Doc | [videos.delete](https://developers.google.com/youtube/data/reference/rest/v3/videos/delete) |

```text
DELETE /youtube/v3/videos?id=VIDEO_ID
```

```text
HTTP/1.1 204 No Content
```

```bash
# Destructive: run only when you mean it.
curl -sS -i -X DELETE "$API/videos?id=$VIDEO_ID" -H "Authorization: Bearer $ACCESS_TOKEN"
```

### 4.16 thumbnails.set

| | |
|---|---|
| Method | `POST` |
| URL | `{UPLOAD}/thumbnails/set` |
| Headers | `Authorization`, `Content-Type: image/jpeg` / `image/png` / `application/octet-stream`, `Content-Length` |
| Query params | `videoId`*, `uploadType=media` (name from the discovery "simple" protocol), `onBehalfOfContentOwner` |
| Request | raw image bytes; no JSON body |
| Response | `youtube#thumbnailSetResponse` with `items[]` |
| What it does | Sets a custom thumbnail, including for Shorts (since 2026-11-03) |
| Doc | [thumbnails.set](https://developers.google.com/youtube/data/reference/rest/v3/thumbnails/set) |

```text
POST /upload/youtube/v3/thumbnails/set?videoId=VIDEO_ID&uploadType=media
Content-Type: image/jpeg

<binary image>
```

```json
{
  "kind": "youtube#thumbnailSetResponse",
  "etag": "ETAG",
  "items": [
    {
      "default": { "url": "https://i.ytimg.com/vi/VIDEO_ID/default.jpg", "width": 120, "height": 90 },
      "medium": { "url": "https://i.ytimg.com/vi/VIDEO_ID/mqdefault.jpg", "width": 320, "height": 180 }
    }
  ]
}
```

```bash
curl -sS -X POST "$UPLOAD/thumbnails/set?videoId=$VIDEO_ID&uploadType=media" \
  -H "Authorization: Bearer $ACCESS_TOKEN" \
  -H "Content-Type: image/jpeg" \
  --data-binary @"$THUMB_FILE" | jq
```

The channel must be **verified** to use custom thumbnails (Help Center), and has an unpublished daily limit (`429 uploadRateLimitExceeded`). For Shorts, call it only after `processingStatus` is `succeeded`, or it might not apply. Shorts thumbnails are center-cropped to 9:16. It fails with `403` while a thumbnail A/B test runs.

### 4.17 captions.insert

| | |
|---|---|
| Method | `POST` |
| URL | `{UPLOAD}/captions` |
| Headers | `Authorization`, `Content-Type: multipart/related; boundary=...` |
| Query params | `part=snippet`*, `uploadType=multipart`, `onBehalfOfContentOwner`; `sync` is deprecated |
| Request | metadata `snippet.videoId`*, `snippet.language`* (BCP-47), `snippet.name`* (max 150 bytes), `snippet.isDraft`; plus the caption file **with timing codes** |
| Response | `caption` resource |
| What it does | Adds a subtitle track |
| Doc | [captions.insert](https://developers.google.com/youtube/data/reference/rest/v3/captions/insert) |

> [!NOTE]
> The captions page requires a media upload but does not show the wire format. The command below uses Google's standard `multipart/related` layout (metadata first, file second), which the discovery document declares as supported for this method. **Test it before relying on it.**

```json
{ "snippet": { "videoId": "VIDEO_ID", "language": "en", "name": "English", "isDraft": false } }
```

```json
{
  "kind": "youtube#caption",
  "etag": "ETAG",
  "id": "CAPTION_ID",
  "snippet": {
    "videoId": "VIDEO_ID",
    "trackKind": "standard",
    "language": "en",
    "name": "English",
    "isDraft": false,
    "status": "serving"
  }
}
```

```bash
BOUNDARY="yt_caption_$(openssl rand -hex 8)"
{
  printf -- '--%s\r\nContent-Type: application/json; charset=UTF-8\r\n\r\n' "$BOUNDARY"
  jq -cn --arg id "$VIDEO_ID" '{snippet: {videoId: $id, language: "en", name: "English", isDraft: false}}'
  printf -- '\r\n--%s\r\nContent-Type: application/octet-stream\r\n\r\n' "$BOUNDARY"
  cat "$CAPTION_FILE"
  printf -- '\r\n--%s--\r\n' "$BOUNDARY"
} > caption-body.bin
curl -sS -X POST "$UPLOAD/captions?part=snippet&uploadType=multipart" \
  -H "Authorization: Bearer $ACCESS_TOKEN" \
  -H "Content-Type: multipart/related; boundary=$BOUNDARY" \
  --data-binary @caption-body.bin | jq
rm -f caption-body.bin
```

Only the four `snippet` fields above may be set; others give `400 invalidMetadata`. A video can have several tracks per language if names differ (`409 captionExists` otherwise). Check `snippet.status` (`serving`, `syncing`, `failed`).

**Formats:** SubRip `.srt`, SubViewer `.sbv/.sub`, MPsub, LRC, `.cap`; advanced SAMI, RealText, WebVTT, TTML/DFXP; broadcast `.scc` (preferred by YouTube), EBU-STL, `.tds`, `.cin`, `.asc`.

### 4.18 Playlists

#### playlists.list

| | |
|---|---|
| Method | `GET` |
| URL | `{API}/playlists` |
| Headers | `Authorization` |
| Query params | `part`* (`snippet`, `status`, `contentDetails`, `id`, `localizations`, `player`); exactly one of `mine`, `id`, `channelId`; `maxResults` (0-50, default 5), `pageToken`, `hl` |
| Request | empty |
| Response | `youtube#playlistListResponse` |
| What it does | Lets the user pick a playlist |
| Doc | [playlists.list](https://developers.google.com/youtube/data/reference/rest/v3/playlists/list) |

```text
GET /youtube/v3/playlists?part=snippet,status,contentDetails&mine=true&maxResults=50
```

```json
{
  "kind": "youtube#playlistListResponse",
  "etag": "ETAG",
  "pageInfo": { "totalResults": 1, "resultsPerPage": 50 },
  "items": [
    { "id": "PL_ID", "snippet": { "title": "Tutorials" }, "status": { "privacyStatus": "public" }, "contentDetails": { "itemCount": 3 } }
  ]
}
```

```bash
curl -sS "$API/playlists?part=snippet,status,contentDetails&mine=true&maxResults=50" \
  -H "Authorization: Bearer $ACCESS_TOKEN" | jq '.items[] | {id, title: .snippet.title}'
```

#### playlists.insert

| | |
|---|---|
| Method | `POST` |
| URL | `{API}/playlists` |
| Headers | `Authorization`, `Content-Type: application/json` |
| Query params | `part`* (include `snippet` and each writable part in the body), content-owner params |
| Request | `snippet.title`* (1-150), `snippet.description`, `snippet.defaultLanguage`, `status.privacyStatus` (**defaults to private**), `localizations` |
| Response | `playlist` resource |
| What it does | Creates a playlist |
| Doc | [playlists.insert](https://developers.google.com/youtube/data/reference/rest/v3/playlists/insert) |

```json
{ "snippet": { "title": "Tutorials", "description": "How-to videos" }, "status": { "privacyStatus": "private" } }
```

```json
{ "kind": "youtube#playlist", "etag": "ETAG", "id": "PL_ID", "snippet": { "title": "Tutorials" }, "status": { "privacyStatus": "private" } }
```

```bash
export PLAYLIST_ID="$(curl -sS -X POST "$API/playlists?part=snippet,status" \
  -H "Authorization: Bearer $ACCESS_TOKEN" \
  -H "Content-Type: application/json" \
  --data-binary '{"snippet":{"title":"Tutorials","description":"How-to videos"},"status":{"privacyStatus":"private"}}' \
  | jq -r .id)"
echo "$PLAYLIST_ID"
```

#### playlists.update

| | |
|---|---|
| Method | `PUT` |
| URL | `{API}/playlists` |
| Headers | `Authorization`, `Content-Type: application/json` |
| Query params | `part`* |
| Request | `id`*, `snippet.title`*. Omitted `description`, `defaultLanguage`, `localizations` are **cleared**; privacy and podcast status are kept. |
| Response | `playlist` resource |
| What it does | Renames, re-describes, changes privacy (only `PL` and `FL` playlists) |
| Doc | [playlists.update](https://developers.google.com/youtube/data/reference/rest/v3/playlists/update) |

```json
{ "id": "PL_ID", "snippet": { "title": "Tutorials 2027", "description": "How-to videos" }, "status": { "privacyStatus": "unlisted" } }
```

```json
{ "kind": "youtube#playlist", "etag": "ETAG", "id": "PL_ID", "snippet": { "title": "Tutorials 2027" }, "status": { "privacyStatus": "unlisted" } }
```

```bash
jq -n --arg id "$PLAYLIST_ID" '{id: $id, snippet: {title: "Tutorials 2027", description: "How-to videos"}, status: {privacyStatus: "unlisted"}}' \
  | curl -sS -X PUT "$API/playlists?part=snippet,status" \
    -H "Authorization: Bearer $ACCESS_TOKEN" \
    -H "Content-Type: application/json" \
    --data-binary @- | jq
```

#### playlistItems.insert

| | |
|---|---|
| Method | `POST` |
| URL | `{API}/playlistItems` |
| Headers | `Authorization`, `Content-Type: application/json` |
| Query params | `part=snippet`* |
| Request | `snippet.playlistId`*, `snippet.resourceId`* (`kind: youtube#video`, `videoId`), `snippet.position` (manual sort only), `contentDetails.note` |
| Response | `playlistItem` resource |
| What it does | Adds the video to a playlist |
| Doc | [playlistItems.insert](https://developers.google.com/youtube/data/reference/rest/v3/playlistItems/insert) |

```json
{ "snippet": { "playlistId": "PL_ID", "resourceId": { "kind": "youtube#video", "videoId": "VIDEO_ID" } } }
```

```json
{
  "kind": "youtube#playlistItem",
  "etag": "ETAG",
  "id": "PLAYLIST_ITEM_ID",
  "snippet": { "playlistId": "PL_ID", "position": 0, "resourceId": { "kind": "youtube#video", "videoId": "VIDEO_ID" } }
}
```

```bash
export ITEM_ID="$(jq -n --arg p "$PLAYLIST_ID" --arg v "$VIDEO_ID" \
  '{snippet: {playlistId: $p, resourceId: {kind: "youtube#video", videoId: $v}}}' \
  | curl -sS -X POST "$API/playlistItems?part=snippet" \
    -H "Authorization: Bearer $ACCESS_TOKEN" \
    -H "Content-Type: application/json" \
    --data-binary @- | jq -r .id)"
echo "$ITEM_ID"
```

#### playlistItems.list

| | |
|---|---|
| Method | `GET` |
| URL | `{API}/playlistItems` |
| Headers | `Authorization` |
| Query params | `part`* (`snippet`, `contentDetails`, `status`, `id`); one of `playlistId` or `id`; `videoId`, `maxResults` (0-50, default 5), `pageToken` |
| Request | empty |
| Response | `youtube#playlistItemListResponse` |
| What it does | Lists items; with `videoId`, checks whether a video is already there |
| Doc | [playlistItems.list](https://developers.google.com/youtube/data/reference/rest/v3/playlistItems/list) |

```text
GET /youtube/v3/playlistItems?part=snippet&playlistId=PL_ID&maxResults=50
```

```json
{
  "kind": "youtube#playlistItemListResponse",
  "etag": "ETAG",
  "pageInfo": { "totalResults": 1, "resultsPerPage": 50 },
  "items": [ { "id": "PLAYLIST_ITEM_ID", "snippet": { "title": "My video title", "position": 0 } } ]
}
```

```bash
curl -sS "$API/playlistItems?part=snippet&playlistId=$PLAYLIST_ID&maxResults=50" \
  -H "Authorization: Bearer $ACCESS_TOKEN" | jq
```

#### playlistItems.update

| | |
|---|---|
| Method | `PUT` |
| URL | `{API}/playlistItems` |
| Headers | `Authorization`, `Content-Type: application/json` |
| Query params | `part`* (must include `snippet`) |
| Request | `id`*, `snippet.playlistId`*, `snippet.resourceId`*, `snippet.position`, `contentDetails.note` (max 280) |
| Response | `playlistItem` resource |
| What it does | Reorders or annotates. On a manually sorted playlist, omitting `position` moves the item to 0. |
| Doc | [playlistItems.update](https://developers.google.com/youtube/data/reference/rest/v3/playlistItems/update) |

```json
{
  "id": "PLAYLIST_ITEM_ID",
  "snippet": { "playlistId": "PL_ID", "position": 0, "resourceId": { "kind": "youtube#video", "videoId": "VIDEO_ID" } },
  "contentDetails": { "note": "Start here" }
}
```

```json
{ "kind": "youtube#playlistItem", "etag": "ETAG", "id": "PLAYLIST_ITEM_ID", "contentDetails": { "videoId": "VIDEO_ID", "note": "Start here" } }
```

```bash
# Sending position requires a manually sorted playlist (400 manualSortRequired otherwise).
jq -n --arg i "$ITEM_ID" --arg p "$PLAYLIST_ID" --arg v "$VIDEO_ID" \
  '{id: $i, snippet: {playlistId: $p, position: 0, resourceId: {kind: "youtube#video", videoId: $v}}, contentDetails: {note: "Start here"}}' \
  | curl -sS -X PUT "$API/playlistItems?part=snippet,contentDetails" \
    -H "Authorization: Bearer $ACCESS_TOKEN" \
    -H "Content-Type: application/json" \
    --data-binary @- | jq
```

#### playlistItems.delete and playlists.delete

| | Remove item | Delete playlist |
|---|---|---|
| Method | `DELETE` | `DELETE` |
| URL | `{API}/playlistItems` | `{API}/playlists` |
| Headers | `Authorization` | `Authorization` |
| Query params | `id`* (playlist **item** ID) | `id`* (playlist ID) |
| Request | empty | empty |
| Response | `204 No Content` | `204 No Content` |
| What it does | Removes the entry, not the video | Deletes a `PL` playlist |
| Doc | [delete](https://developers.google.com/youtube/data/reference/rest/v3/playlistItems/delete) | [delete](https://developers.google.com/youtube/data/reference/rest/v3/playlists/delete) |

```text
DELETE /youtube/v3/playlistItems?id=PLAYLIST_ITEM_ID
DELETE /youtube/v3/playlists?id=PL_ID
```

```text
HTTP/1.1 204 No Content
```

```bash
curl -sS -i -X DELETE "$API/playlistItems?id=$ITEM_ID" -H "Authorization: Bearer $ACCESS_TOKEN"
curl -sS -i -X DELETE "$API/playlists?id=$PLAYLIST_ID" -H "Authorization: Bearer $ACCESS_TOKEN"
```

### 4.19 Scheduling

There is no separate scheduling API. Set `status.publishAt` with `privacyStatus: private`, at insert (4.7) or later (4.14). YouTube publishes it; our service does not need a timer. To cancel or move a schedule, call `videos.update`. The docs do not say how to remove `publishAt` without changing privacy, so test that case. Custom thumbnail, captions and playlist entry can be added while the video is still private.

### 4.20 Shorts

There is **no Shorts endpoint, flag or field**. Upload with `videos.insert`.

| Rule | Detail |
|---|---|
| Classification | Square or vertical aspect ratio **and** up to 3 minutes (uploads from 2024-10-15; Official Artist Channels from 2025-12-08) |
| Avoid being a Short | Use a wider ratio such as 16:9 |
| Claims | A Short **over 1 minute** with an active Content ID claim of any kind is **blocked globally** |
| Thumbnail | `thumbnails.set` after processing succeeds; 9:16, recommended 2160x3840, minimum height 640 |
| Resolution | The "maximum 1080p" note on the Help page is about Shorts creation in the YouTube app; no API limit is stated |

The docs do not say the API reports whether a video became a Short.

### 4.21 Community posts and other things the API does not do

| Feature | Status |
|---|---|
| Community posts | `posts` resource (`insert`, `imageUpload`, `list`, `update`, `delete`): **pilot, select approved projects only**; General Availability planned for 2027. Text posts (10,000 characters) and image posts (1-10 images). **Treat as unavailable.** |
| Poll, quiz and video posts | Offered in the web UI; not in the `posts` resource |
| Channel discussion / bulletin | Removed (April 2024) |
| Publish from a URL | No such field; you must send the bytes |
| End screens, cards, monetization settings, "related video" link, age restriction choice | No writable field documented for them |
| Video category other than by ID, recording location | Location fields are deprecated and cleared on write |
| Replace the video file of an existing video | No method documented |

---

## 5. Input limits

| Field | Required | Type | Max | Allowed values / notes |
|---|---|---|---|---|
| Video file | yes | binary | 256 GiB (274,877,906,944 bytes); 12 hours; 15 min if channel not verified | `video/*`, `application/octet-stream`. MOV, MPEG-1, MPEG-2, MPEG4, MP4, MPG, AVI, WMV, MPEGPS, FLV, 3GPP, WebM, DNxHR, ProRes, CineForm, HEVC. No audio-only. |
| `snippet.title` | required by RMF for your UI; API falls back to `Slug` or "unknown" | string | 100 characters | UTF-8 without `<` `>`; required on snippet update |
| `snippet.description` | required by RMF for your UI; optional in API | string | 5,000 characters (RMF: 5,000 **bytes**) | no `<` `>`; timestamps from 00:00 make chapters |
| `snippet.tags[]` | no | string[] | 500 characters total | separators count; a tag with spaces costs +2; tags over 100 chars, single ASCII/Latin-1 characters and duplicates are **silently dropped** |
| `snippet.categoryId` | insert: no; snippet update: yes | string | | an `assignable` ID from `videoCategories.list` |
| `snippet.defaultLanguage` | with `localizations` | BCP-47 | | |
| `snippet.defaultAudioLanguage` | no | BCP-47 | | resets to `en-US` if omitted in an update |
| `localizations` | no | map lang to {title, description} | not stated | replaces existing non-default entries |
| `status.privacyStatus` | **always send** | enum | | `public` (default), `unlisted`, `private` |
| `status.publishAt` | no | ISO 8601 | | only private, never published |
| `status.selfDeclaredMadeForKids` | policy: ask or tell the user | boolean | | |
| `status.containsSyntheticMedia` | disclose if true | boolean | | realistic altered or synthetic content |
| `status.license` | no | enum | | `youtube`, `creativeCommon` |
| `status.embeddable` | no | boolean | | default true on upload |
| `status.publicStatsViewable` | no | boolean | | default true on upload |
| `paidProductPlacementDetails.hasPaidProductPlacement` | no, but no default since 2026-11-16 | boolean | | sending the object without the property sets `false` |
| `brandPartner.channelId` / `channelHandle` | no | string | | `UC...` / `@...` |
| `recordingDetails.recordingDate` | no | ISO 8601 | | |
| `notifySubscribers` | no | boolean | | default `true` |
| Thumbnail file | no | binary | 50 MiB (2 MiB for Movies category); min 4 bytes | JPEG, PNG; recommended 3840x2160 (min width 640), Shorts 2160x3840 |
| Caption file | no | binary | **20 MiB** (20-100 MiB fails 503, over 100 MiB 413) | must contain timing |
| Caption `snippet.name` | yes | string | 150 bytes UTF-8 | unique per language and video |
| Caption `snippet.language` | yes | BCP-47 | | |
| Caption `snippet.isDraft` | no | boolean | | default false |
| Playlist `snippet.title` | yes | string | 150 (min 1) | no HTML |
| Playlist `snippet.description` | no | string | 5,000 | no HTML |
| Playlist `status.privacyStatus` | no | enum | | default `private` |
| Playlist item `contentDetails.note` | no | string | 280 | |
| `id` lists, `maxResults` | no | | 50 | |
| Chunk size | when chunking | bytes | no max stated | multiple of 262,144; equal sizes except last |

---

## 6. Errors, quotas, retry and resume

### 6.1 Upload retry rules

| What happens | Action |
|---|---|
| Connection lost, no response | Query status (4.10), resume from `Range` |
| `500`, `502`, `503`, `504` | Exponential backoff, query status, resume |
| `308` | Continue from `Range`; obey `Retry-After` if present |
| `404` on session URI | Session expired: start a **new** session, upload from byte 0 |
| Other `4xx` / other `5xx` | Permanent failure: stop, show the error |
| `401` mid-upload | Refresh the access token, then query status. The docs do not describe this case for resumable sessions. |

Session URIs have a finite but **unstated** lifetime. Google's Python sample retries up to 10 times with exponential backoff.

> [!WARNING]
> **No idempotency key is documented.** If the final response is lost and you start a new session, you can publish a **duplicate** video. Always query the old session first.

### 6.2 Errors to handle

The errors page gives error type and detail. It does not show the JSON error envelope, so capture raw bodies in integration tests.

| HTTP | Reason | Method | Handling |
|---|---|---|---|
| 400 | `badRequest` | insert | no valid media |
| 400 | `invalidTitle`, `invalidDescription`, `invalidTags`, `invalidCategoryId`, `invalidPublishAt`, `invalidRecordingDetails`, `invalidVideoMetadata`, `defaultLanguageNotSet` | insert, update | user error: fix input |
| 400 | `uploadLimitExceeded` | insert | **channel** daily limit (not API quota): retry the next day |
| 400 | `unexpectedPart`, `unknownPart` | any | code bug |
| 400 | `mfkWrite` | various | not allowed on made-for-kids items |
| 401 | `authError`, `expired` | any | refresh once, then reconnect |
| 401 | `youtubeSignupRequired` | any | tell the user to create a channel |
| 403 | `quotaExceeded` | any | stop until midnight Pacific |
| 403 | `rateLimitExceeded` | any, update | back off |
| 403 | `insufficientPermissions` | any | missing scope: re-consent |
| 403 | `forbidden` | insert, update, delete, thumbnails, captions | not permitted; uploading may be paused for channel security |
| 403 | `forbiddenPrivacySetting`, `forbiddenLicenseSetting` | insert, update | fix value |
| 403 | `authenticatedUserAccountSuspended` / `Closed`, `channelSuspended` / `Closed` | any | disable connection |
| 404 | `videoNotFound`, `playlistNotFound`, `playlistItemNotFound`, `captionNotFound` | various | stale ID |
| 409 | `conflict` | update | retry |
| 409 | `captionExists`, `videoAlreadyInPlaylist` | captions, playlistItems | treat as already done or rename |
| 400 | `manualSortRequired`, `invalidPlaylistItemPosition`, `playlistOperationUnsupported` | playlist items | fix request |
| 403 | `playlistContainsMaximumNumberOfVideos` | playlistItems.insert | playlist full |
| 400 | `maxPlaylistExceeded` | playlists.insert | channel has too many playlists |
| 429 | `RATE_LIMIT_EXCEEDED`, `SERVICE_UNAVAILABLE` | playlists insert/update | back off (public/unlisted rate limit) |
| 429 | `uploadRateLimitExceeded` | thumbnails.set | retry later |
| 400 | `invalidImage`, `mediaBodyRequired` | thumbnails.set | bad file |
| 400 | `contentRequired`, `invalidMetadata`, `nameTooLong` | captions.insert | fix input |
| 413 | `uploadTooLarge` | uploads | reject before sending |
| 501 | `notImplemented` | insert | used a non-resumable upload |
| 503 | `backendError` | any | backoff (for captions, also check the size) |
| OAuth | `access_denied`, `invalid_grant`, `redirect_uri_mismatch`, `invalid_client`, `deleted_client`, `admin_policy_enforced`, `disallowed_useragent`, `org_internal`, `invalid_request` | auth | `invalid_grant` = reconnect |

### 6.3 Quota

| Bucket | Default per project | Cost |
|---|---|---|
| Video uploads (`videos.insert`) | 100/day, 100/minute | 1 per call |
| `search.list` | 100/day | 1 per call (not used here) |
| Everything else | 10,000 units/day | table in section 3 |

- Every request costs at least 1 unit, **including failed ones**. Each extra page costs again.
- Resets at midnight **Pacific Time**.
- More quota requires a compliance audit, then the same extension form.
- Per-minute limits for other methods are not stated on the pages read.

**Budget per publish** (our estimate from the table): upload only = 1 upload slot + about 5 polls. With thumbnail, playlist and captions = 50 + 50 + 400 + polls, about 510 units, so **about 19 full publishes per day** across all users before the 10,000 pool runs out. Without captions, roughly 95.

---

## 7. Concerns and design implications

### 7.1 How it differs from the other platforms (as built in this repo)

| | YouTube | LinkedIn | Instagram |
|---|---|---|---|
| Media delivery | **Push** bytes to one session URI | Push parts to URLs LinkedIn returns, then finalize | **Pull:** Instagram downloads from a public URL |
| Public media URL needed | No | No | Yes |
| Publish step | The upload **is** the publish | Upload, then create a post | Create container, wait, publish |
| Processing wait | After publishing (poll) | Before posting | Before publishing |
| Native scheduling | Yes (`publishAt`) | see `linkedin.md` | see `instagram.md` |

### 7.2 Design requirements

1. **Persist upload state:** session URI (encrypted), total size, confirmed offset, video ID. Resume after restarts. Keep the source file until the video ID is stored.
2. **Make publishing a state machine:** `UPLOADING -> UPLOADED -> PROCESSING -> (PUBLISHED | SCHEDULED | FAILED | REJECTED)`, then optional extras. A failed thumbnail or caption must not re-upload the video.
3. **Success is not `201`.** Processing can fail and YouTube can reject (copyright, duplicate, length).
4. **Quota is per deployment, shared by all users.** Queue jobs, count units, handle `quotaExceeded` by deferring to the Pacific reset, poll with backoff.
5. **Scopes drive features.** Decide before verification: `youtube.upload` + `youtube.readonly` (upload, thumbnail, status) or `youtube.force-ssl` (all). Store the granted `scope` per connection.
6. **Tokens:** encrypt at rest; refresh before expiry using `expires_in`; serialize refreshes per connection; handle `invalid_grant`; offer "Disconnect" that revokes and deletes.
7. **Bring your own Google project.** A public repo cannot ship credentials; document section 2 for deployers.
8. **Check length before upload:** if `longUploadsStatus` is not `allowed`, reject videos over 15 minutes.

### 7.3 Policy obligations that change the product

| Requirement | Source |
|---|---|
| Upload screen shows: "By clicking 'upload,' you certify that the content you are uploading complies with the YouTube Terms of Service (including the YouTube Community Guidelines) at https://www.youtube.com/t/terms. Please be sure not to violate others' copyright or privacy rights." (mobile: http://m.youtube.com/terms) | ToS 9.1 |
| Let users mark "made for kids", or tell them to do it on YouTube immediately | ToS 9.1 |
| User must be able to set title, description and public/unlisted/private | RMF |
| Users can select and deselect each target platform | RMF |
| Do not truncate, append to or alter user text without explicit consent | Developer Policies III.C |
| YouTube actions clearly labelled and started by the user; no automated uploads without prior specific consent | Developer Policies |
| Privacy policy accepted before use, linking the Google Privacy Policy and https://security.google.com/settings/security/permissions; own terms bind users to YouTube ToS | Developer Policies III.A |
| Easy in-app revoke; delete data within 7 days (30 days if revoked at Google) | III.D, III.E |
| Stored API data (channel title, video status) refreshed or deleted every 30 days; re-check authorization every 30 days | III.E.4 |
| One API project per client; no credentials in open-source code | III.D |

### 7.4 Gaps in the current adapter

Observed in `YouTubeAdapter.java` on 2026-12-15:

| Gap | Effect |
|---|---|
| Single `PUT`, no status query or resume | Any interruption restarts the upload; duplicate risk |
| Scopes are `youtube.upload youtube.readonly` | No update, delete, playlists or captions |
| Granted scopes not checked | Partial consent fails late |
| `notifySubscribers` not sent | Subscribers are notified by default |
| No `containsSyntheticMedia` or paid placement declaration | User cannot disclose |
| Title check uses Java `length()` and allows `<` `>` | Emoji counted twice; `<` `>` rejected only by YouTube |
| No processing poll in the adapter | Failures and rejections are not surfaced |

---

## 8. Conflicts and gaps in the official docs

| # | Issue | What we assume |
|---|---|---|
| 1 | [Videos locked as private](https://support.google.com/youtube/answer/7300965) still says uploads from an unverified API service are locked private; the revision history (2026-11-02), video resource and audits guide say they are not | The newer API docs. **Verify with one real upload.** |
| 2 | Description limit: 5,000 characters (resource) vs 5,000 bytes (RMF) | Validate at 5,000 UTF-8 bytes to be safe |
| 3 | Discovery declares simple/multipart for `videos.insert`; the errors page says direct media uploads without a session are not handled; no guide covers multipart | Resumable only |
| 4 | Chunk example shows `Content-Length: 524888` with a 524,288-byte range | Typo; length = last - first + 1 |
| 5 | Upload URL appears as `www.googleapis.com/upload/...` (guide), `youtube.googleapis.com/upload/...` (reference) and `/resumable/upload/...` (discovery) | Use the guide's; always use the returned `Location` |
| 6 | [Create credentials](https://developers.google.com/workspace/guides/create-credentials) notes client secrets "aren't used for Web applications"; the OAuth web-server flow marks `client_secret` optional; the Clients page says web apps are private clients with secrets | Send the secret |
| 7 | `containsSyntheticMedia`: revision history (2024) says it is returned; the resource says `videos.list` does not return it | Do not read it back |
| 8 | Size limit: 256 GiB (API) vs "256 GB" (Help Center) | Enforce the lower, 256,000,000,000 bytes, if it ever matters |
| 9 | Guide sample JSON has `categoryId: 22` (number) and `True` | Send a string and lowercase `true` |

**Not stated anywhere we read:** session URI lifetime; channel daily upload and thumbnail limits; `publishAt` maximum horizon; polling interval; per-minute limits for non-upload methods; the JSON error envelope; the sensitivity category of each YouTube scope.

**Not tested:** no command here was executed against Google. The multipart caption request, the `uploadType=media` thumbnail request and `tokeninfo` rest partly on the discovery documents and deserve a first live test.
