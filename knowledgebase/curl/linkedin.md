# LinkedIn: posting to a personal profile

Text, image or video. Checked against the official docs on 2026-12-15; the commands have not been run against LinkedIn.

## 1. Official pages
- Developer portal (sign in, create app): https://www.linkedin.com/developers/apps
- Sign-in flow: https://learn.microsoft.com/en-us/linkedin/shared/authentication/authorization-code-flow
- Posts: https://learn.microsoft.com/en-us/linkedin/marketing/community-management/shares/posts-api
- Images: https://learn.microsoft.com/en-us/linkedin/marketing/community-management/shares/images-api
- Videos: https://learn.microsoft.com/en-us/linkedin/marketing/community-management/shares/videos-api

## 2. Create the developer app
1. Create a LinkedIn Page if you don't have one (LinkedIn requires one to own the app).
2. Create the app: https://www.linkedin.com/developers/apps/new
3. **Products** tab: add **Sign In with LinkedIn using OpenID Connect** and **Share on LinkedIn**. Both are self-serve.
4. **Auth** tab: add the redirect URL `https://your-domain.example/social-publisher/callback/linkedin`
5. **Auth** tab: copy the Client ID and Client Secret.

## 3. Values to capture

| Value | Where it comes from | Export as | Who sets it |
|---|---|---|---|
| Client ID | Auth tab | `LINKEDIN_CLIENT_ID` | You, when starting the app |
| Client Secret | Auth tab | `LINKEDIN_CLIENT_SECRET` | You, when starting the app |
| Redirect base | Your domain | `OAUTH_REDIRECT_BASE` | You, when starting the app |
| Access token (60 days) | Sign-in | not exported | The app stores it, encrypted |
| Person ID | `/v2/userinfo` | not exported | The app stores it |

For the curl commands below, export these in your terminal (bash, with `jq` installed):

```bash
export LINKEDIN_CLIENT_ID="replace"
export LINKEDIN_CLIENT_SECRET="replace"
export REDIRECT_URI="https://your-domain.example/social-publisher/callback/linkedin"
```

## 4. APIs we call

| # | Method | API | What it does |
|---|---|---|---|
| 1 | GET | `www.linkedin.com/oauth/v2/authorization` | User signs in and approves |
| 2 | POST | `www.linkedin.com/oauth/v2/accessToken` | Exchange the code for a token |
| 3 | GET | `api.linkedin.com/v2/userinfo` | Get the person ID |
| 4 | POST | `api.linkedin.com/rest/images?action=initializeUpload` | Image: get an upload URL |
| 5 | PUT | the returned `uploadUrl` | Image: send the file |
| 6 | POST | `api.linkedin.com/rest/videos?action=initializeUpload` | Video: get upload URLs |
| 7 | PUT | each returned `uploadUrl` | Video: send each part |
| 8 | POST | `api.linkedin.com/rest/videos?action=finalizeUpload` | Video: join the parts |
| 9 | GET | `api.linkedin.com/rest/videos/{urn}` | Video: wait until ready |
| 10 | POST | `api.linkedin.com/rest/posts` | Publish |

Text post: 10. Image post: 4, 5, 10. Video post: 6 to 10.

**Headers on every `/rest/...` call:** `Authorization: Bearer <token>`, `Linkedin-Version: 202611`, `X-Restli-Protocol-Version: 2.0.0`, `Content-Type: application/json`.

## 5. Sign in

### Our callback URL

> [!IMPORTANT]
> The callback must be on the server where the app runs: `https://<your domain>/social-publisher/callback/linkedin`. `your-domain.example` is a placeholder; we have not chosen a domain yet.
>
> It is **not** `ravi115.github.io/social-publisher` (removed 2026-12-14). GitHub Pages serves only static files, so it cannot run the app, receive the code or hold the client secret. Those pages only forwarded the browser to `localhost`.

| Item | Value |
|---|---|
| Pattern | `<OAUTH_REDIRECT_BASE>/callback/linkedin` |
| Sample | `https://your-domain.example/social-publisher/callback/linkedin` |
| Register it | In the developer app, exactly as above |
| Start sign-in | Open `https://your-domain.example/social-publisher/connect/linkedin` in a browser |

After the user approves, the platform sends the browser to:

```text
GET https://your-domain.example/social-publisher/callback/linkedin?code=<CODE>&state=<STATE>
```

Our app checks `state`, exchanges the code, stores the encrypted tokens and replies:

```json
{ "id": "3f2b8c1e-5d4a-4e7f-9a10-2b6c8d0e1f23", "platform": "LINKEDIN", "externalId": "<PERSON_ID>",
  "displayName": "<Full Name>", "expiresAt": "2027-02-13T18:00:00Z" }
```

So in the app nobody copies a code. The curl steps below do the same exchange by hand: they use `state=abc123`, which our app rejects without using the code, so you can copy the code from the address bar.

### 1. Authorize (open in a browser)
Request: `response_type=code`, `client_id`, `redirect_uri`, `state`, `scope=openid profile w_member_social`. Response: redirect back with `code` (valid 30 minutes) and `state`.

```bash
echo "https://www.linkedin.com/oauth/v2/authorization?response_type=code&client_id=$LINKEDIN_CLIENT_ID&redirect_uri=$(jq -rn --arg v "$REDIRECT_URI" '$v|@uri')&state=abc123&scope=openid%20profile%20w_member_social"
```

### 2. Get the token

| Headers | Request (form fields) | Response |
|---|---|---|
| `Content-Type: application/x-www-form-urlencoded` | `grant_type`, `code`, `client_id`, `client_secret`, `redirect_uri` | below |

```json
{ "access_token": "<TOKEN>", "expires_in": 5184000, "scope": "openid,profile,w_member_social" }
```

```bash
export CODE="paste-the-code"
export ACCESS_TOKEN="$(curl -sS -X POST https://www.linkedin.com/oauth/v2/accessToken \
  --data-urlencode grant_type=authorization_code \
  --data-urlencode "code=$CODE" \
  --data-urlencode "client_id=$LINKEDIN_CLIENT_ID" \
  --data-urlencode "client_secret=$LINKEDIN_CLIENT_SECRET" \
  --data-urlencode "redirect_uri=$REDIRECT_URI" | jq -r .access_token)"
```

### 3. Get the person ID

```json
{ "sub": "<PERSON_ID>", "name": "<Full Name>" }
```

```bash
export PERSON_ID="$(curl -sS https://api.linkedin.com/v2/userinfo -H "Authorization: Bearer $ACCESS_TOKEN" | jq -r .sub)"
export AUTHOR="urn:li:person:$PERSON_ID"
```

## 6. Publish

Set once for all commands below:

```bash
export H1="Authorization: Bearer $ACCESS_TOKEN"
export H2="Linkedin-Version: 202611"
export H3="X-Restli-Protocol-Version: 2.0.0"
export H4="Content-Type: application/json"
```

### Image upload (4, 5)

```json
{ "initializeUploadRequest": { "owner": "urn:li:person:<PERSON_ID>" } }
```
Response:
```json
{ "value": { "uploadUrl": "https://www.linkedin.com/dms-uploads/...", "image": "urn:li:image:<ID>" } }
```

```bash
export IMAGE_FILE="photo.jpg"
curl -sS -X POST "https://api.linkedin.com/rest/images?action=initializeUpload" \
  -H "$H1" -H "$H2" -H "$H3" -H "$H4" \
  -d "{\"initializeUploadRequest\":{\"owner\":\"$AUTHOR\"}}" > image.json
curl -sS -X PUT "$(jq -r .value.uploadUrl image.json)" -H "$H1" --upload-file "$IMAGE_FILE"
export MEDIA_URN="$(jq -r .value.image image.json)"
```

### Video upload (6 to 9)

```json
{ "initializeUploadRequest": { "owner": "urn:li:person:<PERSON_ID>", "fileSizeBytes": 10485760,
                               "uploadCaptions": false, "uploadThumbnail": false } }
```
Response (one entry per 4 MB part):
```json
{ "value": { "video": "urn:li:video:<ID>", "uploadToken": "",
             "uploadInstructions": [ { "firstByte": 0, "lastByte": 4194303, "uploadUrl": "https://..." } ] } }
```
Each part PUT uses `Content-Type: application/octet-stream`, **no** `Authorization`, and returns an `etag` header. Finalize:
```json
{ "finalizeUploadRequest": { "video": "urn:li:video:<ID>", "uploadToken": "", "uploadedPartIds": ["<etag1>", "<etag2>"] } }
```

```bash
export VIDEO_FILE="video.mp4"
SIZE="$(wc -c < "$VIDEO_FILE" | tr -d ' ')"
curl -sS -X POST "https://api.linkedin.com/rest/videos?action=initializeUpload" \
  -H "$H1" -H "$H2" -H "$H3" -H "$H4" \
  -d "{\"initializeUploadRequest\":{\"owner\":\"$AUTHOR\",\"fileSizeBytes\":$SIZE,\"uploadCaptions\":false,\"uploadThumbnail\":false}}" > video.json
export MEDIA_URN="$(jq -r .value.video video.json)"

: > etags.txt
jq -r '.value.uploadInstructions[] | "\(.firstByte) \(.lastByte) \(.uploadUrl)"' video.json |
while read -r FIRST LAST URL; do
  tail -c +"$((FIRST + 1))" "$VIDEO_FILE" | head -c "$((LAST - FIRST + 1))" > part.bin
  curl -sS -X PUT "$URL" -H "Content-Type: application/octet-stream" --data-binary @part.bin -D headers.txt -o /dev/null
  grep -i '^etag:' headers.txt | sed 's/^[^:]*: *//' | tr -d '\r"' >> etags.txt
done

curl -sS -X POST "https://api.linkedin.com/rest/videos?action=finalizeUpload" \
  -H "$H1" -H "$H2" -H "$H3" -H "$H4" \
  -d "$(jq -Rn --arg v "$MEDIA_URN" --arg t "$(jq -r .value.uploadToken video.json)" \
        '{finalizeUploadRequest:{video:$v, uploadToken:$t, uploadedPartIds:[inputs]}}' < etags.txt)"

# Repeat until status is AVAILABLE (PROCESSING_FAILED means it was rejected)
curl -sS "https://api.linkedin.com/rest/videos/$(jq -rn --arg v "$MEDIA_URN" '$v|@uri')" -H "$H1" -H "$H2" -H "$H3" | jq .status
```

### Publish (10)

Request (leave out `content` for a text post):
```json
{
  "author": "urn:li:person:<PERSON_ID>",
  "commentary": "My post text",
  "visibility": "PUBLIC",
  "distribution": { "feedDistribution": "MAIN_FEED", "targetEntities": [], "thirdPartyDistributionChannels": [] },
  "content": { "media": { "id": "<image or video URN>", "title": "Optional title" } },
  "lifecycleState": "PUBLISHED",
  "isReshareDisabledByAuthor": false
}
```
Response: `201`, empty body, post ID in the `x-restli-id` header.

```bash
curl -sS -i -X POST https://api.linkedin.com/rest/posts -H "$H1" -H "$H2" -H "$H3" -H "$H4" \
  -d "{\"author\":\"$AUTHOR\",\"commentary\":\"My post text\",\"visibility\":\"PUBLIC\",\"distribution\":{\"feedDistribution\":\"MAIN_FEED\",\"targetEntities\":[],\"thirdPartyDistributionChannels\":[]},\"content\":{\"media\":{\"id\":\"$MEDIA_URN\"}},\"lifecycleState\":\"PUBLISHED\",\"isReshareDisabledByAuthor\":false}"
```

## 7. Limits and concerns

| Item | Limit |
|---|---|
| Image | JPG, PNG or GIF, under 36,152,320 pixels |
| Video | MP4, 3 seconds to 30 minutes, up to 500 MB |
| Post text | Maximum not documented |
| Calls | 150 per member per day |

- **Sign-in lasts 60 days.** Refresh tokens are only for approved partners, so the user signs in again.
- **Special characters** `\ | { } @ [ ] ( ) < > # * _ ~` in the text must be escaped with `\` (leave `#` alone for hashtags).
- **Files only.** LinkedIn does not fetch media from a URL.
- **Double posts:** there is no duplicate protection. Never retry step 10 after a timeout.
- **To test:** whether this sign-in is allowed to read the video status (step 9).
