# YouTube: uploading a video to your own channel

Checked against the official docs on 2026-12-15; the commands have not been run against YouTube.

## 1. Official pages
- Developer console (sign in, create project): https://console.cloud.google.com/
- Sign-in flow: https://developers.google.com/identity/protocols/oauth2/web-server
- Upload: https://developers.google.com/youtube/v3/guides/using_resumable_upload_protocol
- Video fields: https://developers.google.com/youtube/v3/docs/videos

## 2. Create the developer app
1. In the console, create a project.
2. **API Library:** enable **YouTube Data API v3**.
3. **Google Auth platform:** set the app name and support email, choose audience **External**.
4. **Data Access:** add the scopes `youtube.upload` and `youtube.readonly`.
5. **Audience:** add your own Google account as a test user.
6. **Clients:** create a **Web application** client with redirect URI `https://your-domain.example/social-publisher/callback/youtube`
7. Copy the Client ID and Client Secret (the secret is shown only once).

## 3. Values to capture

| Value | Where it comes from | Export as | Who sets it |
|---|---|---|---|
| Client ID | Clients | `YOUTUBE_CLIENT_ID` | You, when starting the app |
| Client Secret | Clients | `YOUTUBE_CLIENT_SECRET` | You, when starting the app |
| Redirect base | Your domain | `OAUTH_REDIRECT_BASE` | You, when starting the app |
| Access token (about 1 hour) | Sign-in | not exported | The app stores it, encrypted |
| Refresh token | Sign-in | not exported | The app stores it, encrypted |
| Channel ID | `channels` | not exported | The app stores it |

For the curl commands below, export these in your terminal (bash, with `jq` installed):

```bash
export YOUTUBE_CLIENT_ID="replace"
export YOUTUBE_CLIENT_SECRET="replace"
export REDIRECT_URI="https://your-domain.example/social-publisher/callback/youtube"
```

## 4. APIs we call

| # | Method | API | What it does |
|---|---|---|---|
| 1 | GET | `accounts.google.com/o/oauth2/v2/auth` | User signs in and approves |
| 2 | POST | `oauth2.googleapis.com/token` | Exchange the code for tokens |
| 3 | POST | `oauth2.googleapis.com/token` | Renew the access token |
| 4 | GET | `www.googleapis.com/youtube/v3/channels` | Get the channel |
| 5 | POST | `www.googleapis.com/upload/youtube/v3/videos` | Send title and settings, get an upload address |
| 6 | PUT | the returned `Location` address | Send the file |
| 7 | GET | `www.googleapis.com/youtube/v3/videos` | Check processing |

## 5. Sign in

### Our callback URL

> [!IMPORTANT]
> The callback must be on the server where the app runs: `https://<your domain>/social-publisher/callback/youtube`. `your-domain.example` is a placeholder; we have not chosen a domain yet.
>
> It is **not** `ravi115.github.io/social-publisher` (removed 2026-12-14). GitHub Pages serves only static files, so it cannot run the app, receive the code or hold the client secret. Those pages only forwarded the browser to `localhost`.

| Item | Value |
|---|---|
| Pattern | `<OAUTH_REDIRECT_BASE>/callback/youtube` |
| Sample | `https://your-domain.example/social-publisher/callback/youtube` |
| Register it | In the developer app, exactly as above |
| Start sign-in | Open `https://your-domain.example/social-publisher/connect/youtube` in a browser |

After the user approves, the platform sends the browser to:

```text
GET https://your-domain.example/social-publisher/callback/youtube?code=<CODE>&state=<STATE>
```

Our app checks `state`, exchanges the code, stores the encrypted tokens and replies:

```json
{ "id": "3f2b8c1e-5d4a-4e7f-9a10-2b6c8d0e1f23", "platform": "YOUTUBE", "externalId": "UC...",
  "displayName": "My channel", "expiresAt": "2026-12-15T19:00:00Z" }
```

So in the app nobody copies a code. The curl steps below do the same exchange by hand: they use `state=abc123`, which our app rejects without using the code, so you can copy the code from the address bar.

### 1. Authorize (open in a browser)
`access_type=offline` is what returns a refresh token. Response: redirect back with `code` and `state`.

```bash
echo "https://accounts.google.com/o/oauth2/v2/auth?client_id=$YOUTUBE_CLIENT_ID&redirect_uri=$(jq -rn --arg v "$REDIRECT_URI" '$v|@uri')&response_type=code&access_type=offline&prompt=consent&state=abc123&scope=https://www.googleapis.com/auth/youtube.upload%20https://www.googleapis.com/auth/youtube.readonly"
```

### 2. Get the tokens

| Headers | Request (form fields) |
|---|---|
| `Content-Type: application/x-www-form-urlencoded` | `client_id`, `client_secret`, `code`, `grant_type=authorization_code`, `redirect_uri` |

```json
{ "access_token": "<TOKEN>", "expires_in": 3920, "refresh_token": "<REFRESH>", "scope": "<granted>", "token_type": "Bearer" }
```

```bash
export CODE="paste-the-code"
curl -sS https://oauth2.googleapis.com/token \
  --data-urlencode "client_id=$YOUTUBE_CLIENT_ID" \
  --data-urlencode "client_secret=$YOUTUBE_CLIENT_SECRET" \
  --data-urlencode "code=$CODE" \
  --data-urlencode grant_type=authorization_code \
  --data-urlencode "redirect_uri=$REDIRECT_URI" > token.json
export ACCESS_TOKEN="$(jq -r .access_token token.json)"
export REFRESH_TOKEN="$(jq -r .refresh_token token.json)"
```

### 3. Renew the access token
Request: `client_id`, `client_secret`, `refresh_token`, `grant_type=refresh_token`. Response: a new `access_token`; keep the old refresh token.

```bash
export ACCESS_TOKEN="$(curl -sS https://oauth2.googleapis.com/token \
  --data-urlencode "client_id=$YOUTUBE_CLIENT_ID" \
  --data-urlencode "client_secret=$YOUTUBE_CLIENT_SECRET" \
  --data-urlencode "refresh_token=$REFRESH_TOKEN" \
  --data-urlencode grant_type=refresh_token | jq -r .access_token)"
```

### 4. Get the channel
Headers: `Authorization: Bearer <token>`.

```json
{ "items": [ { "id": "UC...", "snippet": { "title": "My channel" } } ] }
```

```bash
curl -sS "https://www.googleapis.com/youtube/v3/channels?part=snippet&mine=true" \
  -H "Authorization: Bearer $ACCESS_TOKEN" | jq '.items[0] | {id, title: .snippet.title}'
```

## 6. Publish

### 5. Start the upload

| Headers | Query |
|---|---|
| `Authorization`, `Content-Type: application/json`, `X-Upload-Content-Length`, `X-Upload-Content-Type` | `uploadType=resumable`, `part=snippet,status` |

```json
{
  "snippet": { "title": "My video", "description": "About the video" },
  "status":  { "privacyStatus": "private", "selfDeclaredMadeForKids": false }
}
```
Response: `200`, empty body, upload address in the `Location` header.

```bash
export VIDEO_FILE="video.mp4"
SIZE="$(wc -c < "$VIDEO_FILE" | tr -d ' ')"
export UPLOAD_URL="$(curl -sS -D - -o /dev/null -X POST \
  "https://www.googleapis.com/upload/youtube/v3/videos?uploadType=resumable&part=snippet,status" \
  -H "Authorization: Bearer $ACCESS_TOKEN" \
  -H "Content-Type: application/json" \
  -H "X-Upload-Content-Length: $SIZE" \
  -H "X-Upload-Content-Type: video/mp4" \
  -d '{"snippet":{"title":"My video","description":"About the video"},"status":{"privacyStatus":"private","selfDeclaredMadeForKids":false}}' \
  | tr -d '\r' | awk 'tolower($1)=="location:" {print $2}')"
```

### 6. Send the file
Headers: `Authorization`, `Content-Type: video/mp4`. Request: the file bytes.

```json
{ "id": "<VIDEO_ID>", "status": { "uploadStatus": "uploaded", "privacyStatus": "private" } }
```

```bash
export VIDEO_ID="$(curl -sS -X PUT "$UPLOAD_URL" -H "Authorization: Bearer $ACCESS_TOKEN" \
  -H "Content-Type: video/mp4" -T "$VIDEO_FILE" | jq -r .id)"
```

If the connection drops, send `Content-Range: bytes */<size>` with an empty PUT to the same address; the `Range` header says how much arrived, and you continue from there.

### 7. Check processing

```json
{ "items": [ { "status": { "uploadStatus": "processed" }, "processingDetails": { "processingStatus": "succeeded" } } ] }
```

```bash
curl -sS "https://www.googleapis.com/youtube/v3/videos?part=status,processingDetails&id=$VIDEO_ID" \
  -H "Authorization: Bearer $ACCESS_TOKEN" | jq '.items[0]'
```

## 7. Limits and concerns

| Item | Limit |
|---|---|
| Title | 100 characters, no `<` or `>` |
| Description | 5,000 characters, no `<` or `>` |
| File | 256 GB; 15 minutes unless the channel is verified |
| Uploads | 100 per day per Google project, shared by all its users |

- **Always send `privacyStatus`.** Left out, the video is public.
- **While the app is in "Testing",** sign-in expires after 7 days.
- **Before real users:** Google must verify the app, or it is capped at 100 users.
- **Files only.** YouTube does not fetch media from a URL.
- **Double uploads:** there is no duplicate protection. Resume the same upload address; don't start again blindly.
