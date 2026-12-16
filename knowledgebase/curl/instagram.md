# Instagram: posting to your own professional account

Image or reel. Checked against the official docs on 2026-12-15; the commands have not been run against Instagram.

> [!CAUTION]
> Meta's migration guide says newly created apps **can't** set up "Instagram API with Instagram Login" (the sign-in below), while its "Create an app" page says it is added automatically. Check your app's dashboard for **API setup with Instagram login** before relying on this file.

## 1. Official pages
- Developer portal (sign in, create app): https://developers.facebook.com/apps/
- Sign-in flow: https://developers.facebook.com/documentation/instagram-platform/instagram-api-with-instagram-login/business-login
- Publishing: https://developers.facebook.com/documentation/instagram-platform/content-publishing
- Migration guide: https://developers.facebook.com/documentation/instagram-platform/instagram-api-with-instagram-login/migration-guide

## 2. Create the developer app
1. Register as a Meta developer and create an app: https://developers.facebook.com/apps/creation/
2. Add the **Instagram** product and open **API setup with Instagram login**.
3. Make sure your Instagram account is **professional** (Business or Creator).
4. Add that account as a tester under **App Roles**.
5. In the business login settings, add the redirect URI `https://your-domain.example/social-publisher/callback/instagram`
6. Copy the **Instagram** App ID and App Secret from the same settings (not the Meta app's ID at the top of the dashboard).

Posting for people who are not testers also needs Meta's App Review and business verification.

## 3. Values to capture

| Value | Where it comes from | Export as | Who sets it |
|---|---|---|---|
| Instagram App ID | Business login settings | `INSTAGRAM_CLIENT_ID` | You, when starting the app |
| Instagram App Secret | Business login settings | `INSTAGRAM_CLIENT_SECRET` | You, when starting the app |
| Redirect base | Your domain | `OAUTH_REDIRECT_BASE` | You, when starting the app |
| Access token (60 days) | Sign-in | not exported | The app stores it, encrypted |
| Instagram user ID | `/me` | not exported | The app stores it |

For the curl commands below, export these in your terminal (bash, with `jq` installed):

```bash
export INSTAGRAM_CLIENT_ID="replace"
export INSTAGRAM_CLIENT_SECRET="replace"
export REDIRECT_URI="https://your-domain.example/social-publisher/callback/instagram"
export GRAPH="https://graph.instagram.com/v27.0"
```

## 4. APIs we call

| # | Method | API | What it does |
|---|---|---|---|
| 1 | GET | `www.instagram.com/oauth/authorize` | User signs in and approves |
| 2 | POST | `api.instagram.com/oauth/access_token` | Exchange the code for a 1-hour token |
| 3 | GET | `graph.instagram.com/access_token` | Swap it for a 60-day token |
| 4 | GET | `graph.instagram.com/refresh_access_token` | Renew the 60-day token |
| 5 | GET | `graph.instagram.com/v27.0/me` | Get the user ID |
| 6 | POST | `graph.instagram.com/v27.0/{user-id}/media` | Give Instagram the media URL |
| 7 | GET | `graph.instagram.com/v27.0/{container-id}` | Wait until ready |
| 8 | POST | `graph.instagram.com/v27.0/{user-id}/media_publish` | Publish |

## 5. Sign in

### Our callback URL

> [!IMPORTANT]
> The callback must be on the server where the app runs: `https://<your domain>/social-publisher/callback/instagram`. `your-domain.example` is a placeholder; we have not chosen a domain yet.
>
> It is **not** `ravi115.github.io/social-publisher` (removed 2026-12-14). GitHub Pages serves only static files, so it cannot run the app, receive the code or hold the client secret. Those pages only forwarded the browser to `localhost`.

| Item | Value |
|---|---|
| Pattern | `<OAUTH_REDIRECT_BASE>/callback/instagram` |
| Sample | `https://your-domain.example/social-publisher/callback/instagram` |
| Register it | In the developer app, exactly as above |
| Start sign-in | Open `https://your-domain.example/social-publisher/connect/instagram` in a browser |

After the user approves, the platform sends the browser to:

```text
GET https://your-domain.example/social-publisher/callback/instagram?code=<CODE>&state=<STATE>
```

Our app checks `state`, exchanges the code, stores the encrypted tokens and replies:

```json
{ "id": "3f2b8c1e-5d4a-4e7f-9a10-2b6c8d0e1f23", "platform": "INSTAGRAM", "externalId": "<IG_USER_ID>",
  "displayName": "<username>", "expiresAt": "2027-02-13T18:00:00Z" }
```

So in the app nobody copies a code. The curl steps below do the same exchange by hand: they use `state=abc123`, which our app rejects without using the code, so you can copy the code from the address bar.

### 1. Authorize (open in a browser)
Response: redirect back with `code` (valid 1 hour). Remove the `#_` at the end.

```bash
echo "https://www.instagram.com/oauth/authorize?client_id=$INSTAGRAM_CLIENT_ID&redirect_uri=$(jq -rn --arg v "$REDIRECT_URI" '$v|@uri')&response_type=code&state=abc123&scope=instagram_business_basic,instagram_business_content_publish"
```

### 2 and 3. Get the 60-day token

```json
{ "data": [ { "access_token": "<SHORT>", "user_id": "<ID>", "permissions": "..." } ] }
```
then
```json
{ "access_token": "<LONG>", "token_type": "bearer", "expires_in": 5183944 }
```

```bash
export CODE="paste-the-code"
SHORT="$(curl -sS -X POST https://api.instagram.com/oauth/access_token \
  --form-string "client_id=$INSTAGRAM_CLIENT_ID" \
  --form-string "client_secret=$INSTAGRAM_CLIENT_SECRET" \
  --form-string grant_type=authorization_code \
  --form-string "redirect_uri=$REDIRECT_URI" \
  --form-string "code=$CODE" | jq -r '(.data[0] // .).access_token')"
export ACCESS_TOKEN="$(curl -sS -G https://graph.instagram.com/access_token \
  --data-urlencode grant_type=ig_exchange_token \
  --data-urlencode "client_secret=$INSTAGRAM_CLIENT_SECRET" \
  --data-urlencode "access_token=$SHORT" | jq -r .access_token)"
```

### 4. Renew the token
Allowed once the token is 24 hours old and not yet expired.

```bash
curl -sS -G https://graph.instagram.com/refresh_access_token \
  --data-urlencode grant_type=ig_refresh_token \
  --data-urlencode "access_token=$ACCESS_TOKEN" | jq .
```

### 5. Get the user ID

```json
{ "data": [ { "user_id": "<IG_USER_ID>", "username": "<name>" } ] }
```

```bash
export IG_USER_ID="$(curl -sS -G "$GRAPH/me" -H "Authorization: Bearer $ACCESS_TOKEN" \
  --data-urlencode fields=user_id,username | jq -r '(.data[0] // .).user_id')"
```

## 6. Publish

Instagram downloads the media from a **public HTTPS URL**. Headers on 6 and 8: `Authorization: Bearer <token>`, `Content-Type: application/json`.

### 6. Create the container
Image:
```json
{ "image_url": "https://.../photo.jpg", "caption": "My caption" }
```
Reel:
```json
{ "media_type": "REELS", "video_url": "https://.../video.mp4", "caption": "My caption" }
```
Response:
```json
{ "id": "<CONTAINER_ID>" }
```

```bash
export IMAGE_URL="https://your-domain.example/photo.jpg"
export CONTAINER_ID="$(curl -sS -X POST "$GRAPH/$IG_USER_ID/media" \
  -H "Authorization: Bearer $ACCESS_TOKEN" -H "Content-Type: application/json" \
  -d "{\"image_url\":\"$IMAGE_URL\",\"caption\":\"My caption\"}" | jq -r .id)"
```

For a reel, send this body instead: `{"media_type":"REELS","video_url":"$VIDEO_URL","caption":"My caption"}`

### 7. Wait until ready
Check once a minute, for up to 5 minutes. `FINISHED` = publish; `IN_PROGRESS` = wait; `ERROR` or `EXPIRED` = start again; `PUBLISHED` = already posted.

```json
{ "status_code": "FINISHED", "id": "<CONTAINER_ID>" }
```

```bash
curl -sS -G "$GRAPH/$CONTAINER_ID" -H "Authorization: Bearer $ACCESS_TOKEN" \
  --data-urlencode fields=status_code | jq .
```

### 8. Publish

```json
{ "creation_id": "<CONTAINER_ID>" }
```
Response:
```json
{ "id": "<MEDIA_ID>" }
```

```bash
curl -sS -X POST "$GRAPH/$IG_USER_ID/media_publish" \
  -H "Authorization: Bearer $ACCESS_TOKEN" -H "Content-Type: application/json" \
  -d "{\"creation_id\":\"$CONTAINER_ID\"}" | jq .
```

## 7. Limits and concerns

| Item | Limit |
|---|---|
| Image | **JPEG only**, up to 8 MB, shape between 4:5 and 1.91:1 |
| Reel | MP4 or MOV, 3 seconds to 15 minutes, up to 300 MB |
| Caption | 2,200 characters, 30 hashtags, 20 mentions |
| Posts per day | 50 or 100 (the docs disagree) |

- **URL only.** With this sign-in we cannot send the file; an uploaded file must first be placed in S3/R2.
- **A container expires after 24 hours.**
- **A published post cannot be deleted** through this API.
- **Double posts:** after a timeout on step 8, check step 7; `PUBLISHED` means it worked.
