# Instagram (Meta) publishing API reference

> **Purpose:** design input for the social-publisher service (OAuth login, encrypted token storage, media staged to S3/R2 and pulled by Meta).
> **Researched:** 2026-12-15, from `developers.facebook.com` only. **Latest Graph API version:** `v27.0`.
> **Placeholders only.** `<...>` values and `your-domain.example` must be replaced. Never commit real tokens, secrets or account IDs.

> [!CAUTION]
> **Decide this before building.** Meta's [migration guide](https://developers.facebook.com/documentation/instagram-platform/instagram-api-with-instagram-login/migration-guide) says: *"Newly created apps can't set up the Instagram API with Instagram Login."* (Meta)
> Our planned flow is **Business Login for Instagram**, which is that setup. Other pages (for example [Create an app](https://developers.facebook.com/documentation/instagram-platform/create-an-instagram-app)) still describe it as added automatically. The docs conflict.
> **Check in the App Dashboard whether our Meta app shows "API setup with Instagram login".** If it does not, we must use [Unified Login](#419-alternate-flow-a-unified-login) (different login URL, token, host and account ID).

## Contents

1. [Official documentation](#1-official-documentation)
2. [Credentials and authentication](#2-credentials-and-authentication)
3. [API summary](#3-api-summary)
4. [APIs in detail](#4-apis-in-detail)
5. [Input limits](#5-input-limits)
6. [Errors, rate limits, retries](#6-errors-rate-limits-retries)
7. [Concerns and design implications](#7-concerns-and-design-implications)

### The three API setups

| | **Instagram Login** (this file's main path) | **Unified Login** | **Facebook Login** |
|---|---|---|---|
| Meta's positioning | Existing integrations; no end date announced | Recommended for new; new features only here | Page-linked integrations |
| User logs in with | Instagram | Instagram or Facebook | Facebook |
| Facebook Page | Not required | Not required | **Required** |
| Business portfolio | Not required by login | **Required** | Depends on configuration |
| Token | Instagram User token (60 days, refreshable) | Business Integration System User token | Facebook User / Page token |
| API host | `graph.instagram.com` | `graph.facebook.com` | `graph.facebook.com` |
| Publish permission | `instagram_business_content_publish` | `instagram_content_publish` | `instagram_content_publish` |
| Resumable upload (`rupload`) | **Not available** (see [4.18](#418-resumable-upload-facebook-login-for-business-only)) | Listed | Listed |
| Delete published media | **Not documented** | **Not documented** | Documented |

---

## 1. Official documentation

All read on **2026-12-15**. `IP` = `https://developers.facebook.com/documentation/instagram-platform`.

| Page | Link |
|---|---|
| Documentation index | [IP/llms.txt](https://developers.facebook.com/documentation/instagram-platform/llms.txt) |
| Platform overview | [IP/overview](https://developers.facebook.com/documentation/instagram-platform/overview) |
| Create an Instagram app | [IP/create-an-instagram-app](https://developers.facebook.com/documentation/instagram-platform/create-an-instagram-app) |
| Instagram Login: landing | [IP/instagram-api-with-instagram-login](https://developers.facebook.com/documentation/instagram-platform/instagram-api-with-instagram-login) |
| Business Login for Instagram | [.../business-login](https://developers.facebook.com/documentation/instagram-platform/instagram-api-with-instagram-login/business-login) |
| Instagram Login: get started | [.../get-started](https://developers.facebook.com/documentation/instagram-platform/instagram-api-with-instagram-login/get-started) |
| Migration to Unified Login | [.../migration-guide](https://developers.facebook.com/documentation/instagram-platform/instagram-api-with-instagram-login/migration-guide) |
| OAuth authorize | [IP/reference/oauth-authorize](https://developers.facebook.com/documentation/instagram-platform/reference/oauth-authorize) |
| Access token | [IP/reference/access_token](https://developers.facebook.com/documentation/instagram-platform/reference/access_token) |
| Refresh token | [IP/reference/refresh_access_token](https://developers.facebook.com/documentation/instagram-platform/reference/refresh_access_token) |
| /me | [IP/reference/me](https://developers.facebook.com/documentation/instagram-platform/reference/me) |
| Content publishing | [IP/content-publishing](https://developers.facebook.com/documentation/instagram-platform/content-publishing) |
| Resumable uploads | [IP/content-publishing/resumable-uploads](https://developers.facebook.com/documentation/instagram-platform/content-publishing/resumable-uploads) |
| Audio API | [IP/content-publishing/audio-api](https://developers.facebook.com/documentation/instagram-platform/content-publishing/audio-api) |
| Caption add-ons | [IP/content-publishing/caption-add-ons](https://developers.facebook.com/documentation/instagram-platform/content-publishing/caption-add-ons) |
| IG User | [.../reference/ig-user](https://developers.facebook.com/documentation/instagram-platform/instagram-graph-api/reference/ig-user) |
| IG User media | [.../reference/ig-user/media](https://developers.facebook.com/documentation/instagram-platform/instagram-graph-api/reference/ig-user/media) |
| Media publish | [.../reference/ig-user/media_publish](https://developers.facebook.com/documentation/instagram-platform/instagram-graph-api/reference/ig-user/media_publish) |
| Content publishing limit | [.../reference/ig-user/content_publishing_limit](https://developers.facebook.com/documentation/instagram-platform/instagram-graph-api/reference/ig-user/content_publishing_limit) |
| Stories | [.../reference/ig-user/stories](https://developers.facebook.com/documentation/instagram-platform/instagram-graph-api/reference/ig-user/stories) |
| IG Container | [.../reference/ig-container](https://developers.facebook.com/documentation/instagram-platform/instagram-graph-api/reference/ig-container) |
| IG Media (read, update, delete) | [IP/reference/instagram-media](https://developers.facebook.com/documentation/instagram-platform/reference/instagram-media) |
| Media children | [.../reference/ig-media/children](https://developers.facebook.com/documentation/instagram-platform/instagram-graph-api/reference/ig-media/children) |
| Comment moderation | [IP/comment-moderation](https://developers.facebook.com/documentation/instagram-platform/comment-moderation) |
| Media comments / comment / replies | [.../ig-media/comments](https://developers.facebook.com/documentation/instagram-platform/instagram-graph-api/reference/ig-media/comments), [.../ig-comment](https://developers.facebook.com/documentation/instagram-platform/instagram-graph-api/reference/ig-comment), [.../ig-comment/replies](https://developers.facebook.com/documentation/instagram-platform/instagram-graph-api/reference/ig-comment/replies) |
| Error codes | [.../reference/error-codes](https://developers.facebook.com/documentation/instagram-platform/instagram-graph-api/reference/error-codes) |
| Changelog | [IP/changelog](https://developers.facebook.com/documentation/instagram-platform/changelog) |
| App Review | [IP/app-review](https://developers.facebook.com/documentation/instagram-platform/app-review) |
| Webhooks | [IP/webhooks](https://developers.facebook.com/documentation/instagram-platform/webhooks), [setup](https://developers.facebook.com/documentation/instagram-platform/webhooks/setup), [fields](https://developers.facebook.com/documentation/instagram-platform/webhooks/fields) |
| Unified Login | [landing](https://developers.facebook.com/documentation/instagram-platform/instagram-api-with-unified-login), [get started](https://developers.facebook.com/documentation/instagram-platform/instagram-api-with-unified-login/get-started), [authentication](https://developers.facebook.com/documentation/instagram-platform/instagram-api-with-unified-login/authentication), [permissions](https://developers.facebook.com/documentation/instagram-platform/instagram-api-with-unified-login/permissions), [troubleshooting](https://developers.facebook.com/documentation/instagram-platform/instagram-api-with-unified-login/eligibility-and-troubleshooting) |
| Facebook Login for Business (Instagram) | [.../business-login-for-instagram](https://developers.facebook.com/documentation/instagram-platform/instagram-api-with-facebook-login/business-login-for-instagram), [get started](https://developers.facebook.com/documentation/instagram-platform/instagram-api-with-facebook-login/get-started) |
| Facebook Login for Business (general) | [facebook-login-for-business](https://developers.facebook.com/documentation/facebook-login/facebook-login-for-business), [manual flow](https://developers.facebook.com/documentation/facebook-login/guides/advanced/manual-flow), [long-lived tokens](https://developers.facebook.com/documentation/facebook-login/guides/access-tokens/get-long-lived) |
| Meta app setup | [register](https://developers.facebook.com/documentation/development/register), [create an app](https://developers.facebook.com/documentation/development/create-an-app), [app modes](https://developers.facebook.com/documentation/development/build-and-test/app-modes), [access levels](https://developers.facebook.com/documentation/development/graph-api/overview/access-levels), [business verification](https://developers.facebook.com/documentation/development/release/business-verification), [data deletion](https://developers.facebook.com/documentation/development/create-an-app/app-dashboard/data-deletion-callback) |
| Graph API | [rate limiting](https://developers.facebook.com/docs/graph-api/overview/rate-limiting), [error handling](https://developers.facebook.com/docs/graph-api/guides/error-handling), [secure requests](https://developers.facebook.com/docs/graph-api/guides/secure-requests), [versions](https://developers.facebook.com/documentation/development/graph-api/changelog) |

> [!WARNING]
> **Could not be read:** [Instagram Login > Upload media](https://developers.facebook.com/documentation/instagram-platform/instagram-api-with-instagram-login/upload-media). The index describes it as resumable upload to Meta servers, but the page rendered with **no body** (plain fetch and browser). See [4.18](#418-resumable-upload-facebook-login-for-business-only).

---

## 2. Credentials and authentication

### 2.1 One-time setup (app owner)

1. **Register as a Meta developer** while logged in to Facebook: accept Platform Terms and Developer Policies, confirm phone and email.
2. **Create the app** at <https://developers.facebook.com/apps/creation/>. Name and contact email are required.
   - The Instagram guide: use case **Other**, app type **Business** (required to add the Instagram product).
   - Newer dashboard flow: pick a use case. For Unified Login it is **Manage messaging & content on Instagram**. Use cases cannot be removed later.
3. **Connect a business portfolio** (**App settings > Basic**). Required to publish the app, and for Unified Login.
4. **Add the Instagram product** (**Set up**). Open **Instagram > API setup with Instagram login**. See the caution at the top if it is missing.
5. **Prepare the Instagram account:** it must be a **professional** account (Business or Creator). Personal accounts cannot use the API. For dashboard token generation the guide says the account must be **public**. The switch to professional is done in the Instagram app ([Meta help](https://help.instagram.com/502981923235522)).
6. **Add testers** (Standard Access): **App Roles > Roles** or **API setup with Instagram login > Generate access tokens**. The Unified Login pages describe the invite path: add as **Instagram Tester** (up to 50), then accept on instagram.com under **Settings > Website permissions > Apps and websites > Tester Invites**.
7. **Set up Instagram business login** (step 3 in the dashboard):
   - **OAuth redirect URIs:** `https://your-domain.example/social-publisher/callback/instagram`. Matching is exact. The dashboard may add a trailing slash, so re-check the saved value.
   - **Deauthorize callback URL** and **Data deletion request URL**.
8. **Copy the Instagram App ID and Instagram App Secret** from **Business login settings**. These are **not** the Meta app ID and secret shown at the top of the dashboard.
9. *(Optional smoke test)* **Generate token** in the dashboard gives a **long-lived (60 day)** token without any OAuth code.

### 2.2 Access levels, App Review, business verification

| | Standard Access | Advanced Access |
|---|---|---|
| Who can connect | Accounts you own or manage, with a role on the app | Any professional account |
| App Review | Not required | **Required**, per permission |
| Business Verification | Not required | **Required** (the access-levels page words it as "may have to") |
| App mode | Development is enough | Must be **Live** for non-role users |

Because our service connects other people's accounts, plan for **Advanced Access**.

**App Review checklist**

1. App settings: icon **1024x1024**, **privacy policy URL** (must explain how to request data deletion), **app category**, **business email**.
2. Make at least **one successful API call** with each permission before requesting it.
3. Step-by-step instructions (and test credentials if needed) for reviewers to log in to our app.
4. For each permission: usage description and a **screencast** of the end-to-end flow, in English or captioned. The login button must be visible and follow brand guidelines.
5. Request only what is used: `instagram_business_basic`, `instagram_business_content_publish` (add `instagram_business_manage_comments` only for [4.17](#417-update-media-comments-on-or-off)).
6. Submit, then switch the app to **Live**. Complete the yearly **Data Use Checkup**.

> [!NOTE]
> Instagram Login supports **web and mobile web only**. The App Review page spells the permission `instagram_business_content_publishing`; every other page uses `instagram_business_content_publish`. Use the latter in `scope`.

**Data deletion callback:** Meta POSTs a `signed_request` (HMAC-SHA256 with the app secret). Reply with `{ "url": "<status page>", "confirmation_code": "<code>" }`.

### 2.3 Login sequence

```mermaid
sequenceDiagram
    autonumber
    actor U as User
    participant S as social-publisher
    participant IG as instagram.com
    participant API as api.instagram.com
    participant G as graph.instagram.com
    U->>S: Connect Instagram
    S->>IG: Redirect /oauth/authorize (client_id, redirect_uri, scope, state)
    IG->>U: Login and consent
    IG->>S: redirect_uri with code (or error=access_denied)
    S->>S: Verify state, strip trailing hash-underscore from code
    S->>API: POST /oauth/access_token (code)
    API-->>S: short-lived token (1 h), user_id, permissions
    S->>G: GET /access_token (ig_exchange_token)
    G-->>S: long-lived token (60 days)
    S->>G: GET /v27.0/me?fields=user_id,username
    S->>S: Encrypt and store token + expiry
    loop before expiry, token at least 24 h old
        S->>G: GET /refresh_access_token
    end
```

### 2.4 Publish sequence

```mermaid
sequenceDiagram
    autonumber
    participant S as social-publisher
    participant O as S3 / R2
    participant G as graph.instagram.com
    S->>O: Stage file, create fetchable HTTPS URL
    S->>G: GET /{ig-user-id}/content_publishing_limit
    S->>G: POST /{ig-user-id}/media (image_url or video_url)
    G-->>S: container id
    G->>O: Meta downloads the file
    loop once per minute, at most 5 minutes
        S->>G: GET /{container-id}?fields=status_code
    end
    S->>G: POST /{ig-user-id}/media_publish (creation_id)
    G-->>S: media id
    S->>G: GET /{media-id}?fields=permalink
    S->>O: Delete staged file
```

---

## 3. API summary

Permissions are for **Instagram Login**. `basic` = `instagram_business_basic`, `publish` = `instagram_business_content_publish`, `comments` = `instagram_business_manage_comments`. `{v}` = `v27.0`.

| # | Method | API (URL) | What it does | Permission |
|---|---|---|---|---|
| 4.1 | GET | `https://www.instagram.com/oauth/authorize` | Login and consent window | requests scopes |
| 4.2 | POST | `https://api.instagram.com/oauth/access_token` | Code to short-lived token | app secret |
| 4.3 | GET | `https://graph.instagram.com/access_token` | Short-lived to long-lived | `basic` + app secret |
| 4.4 | GET | `https://graph.instagram.com/refresh_access_token` | Extend by 60 days | `basic` |
| 4.5 | GET | `https://graph.instagram.com/{v}/me` | Account ID and username | `basic` |
| 4.6 | GET | `.../{v}/{ig-user-id}/content_publishing_limit` | Publish quota used | `basic`, `publish` |
| 4.7 | POST | `.../{v}/{ig-user-id}/media` | Image container | `basic`, `publish` |
| 4.8 | POST | `.../{v}/{ig-user-id}/media` | Reel container | `basic`, `publish` |
| 4.9 | POST | `.../{v}/{ig-user-id}/media` | Story container | `basic`, `publish` |
| 4.10 | POST | `.../{v}/{ig-user-id}/media` | Carousel child containers | `basic`, `publish` |
| 4.11 | POST | `.../{v}/{ig-user-id}/media` | Carousel parent container | `basic`, `publish` |
| 4.12 | GET | `.../{v}/{container-id}` | Container status | `basic`, `publish` |
| 4.13 | POST | `.../{v}/{ig-user-id}/media_publish` | Publish a container | `basic`, `publish` |
| 4.14 | GET | `.../{v}/{media-id}` | Media details, permalink, children | `basic` |
| 4.15 | GET | `.../{v}/{ig-user-id}/media` and `/stories` | List published media | `basic` |
| 4.16 | DELETE | `https://graph.facebook.com/{v}/{media-id}` | Delete (**Facebook Login only**) | `instagram_basic`, `instagram_manage_contents` |
| 4.17 | POST | `.../{v}/{media-id}?comment_enabled=` | Comments on or off | `basic`, `comments` |
| 4.18 | POST | `https://rupload.facebook.com/ig-api-upload/{v}/{container-id}` | Byte upload (**Facebook Login for Business only**) | `instagram_basic`, `instagram_content_publish` |

---

## 4. APIs in detail

### Set these first

Run everything in **bash** (on macOS type `bash` first; zsh rejects some interactive comments and variable names). Needs `curl` and `jq`.

```bash
export API_VERSION="v27.0"
export GRAPH="https://graph.instagram.com/$API_VERSION"

export APP_ID="<INSTAGRAM_APP_ID>"
export APP_SECRET="<INSTAGRAM_APP_SECRET>"
export REDIRECT_URI="https://your-domain.example/social-publisher/callback/instagram"

# Filled in by 4.2 to 4.5, or paste a dashboard-generated token
export ACCESS_TOKEN="<LONG_LIVED_ACCESS_TOKEN>"
export IG_USER_ID="<IG_USER_ID>"

# Media must be fetchable by Meta with no login
export IMAGE_URL="https://your-domain.example/media/photo.jpg"
export IMAGE_URL_2="https://your-domain.example/media/photo2.jpg"
export VIDEO_URL="https://your-domain.example/media/video.mp4"
export COVER_URL="https://your-domain.example/media/cover.jpg"
export CAPTION="Hello from the API #test"
export ALT_TEXT="Short description of the picture"

# Poll a container: once a minute, up to 5 minutes (Meta's recommendation)
wait_container() {
  local id="$1" i code
  for i in 0 1 2 3 4 5; do
    code=$(curl -sS -G "$GRAPH/$id" \
      -H "Authorization: Bearer $ACCESS_TOKEN" \
      --data-urlencode "fields=status_code,status" | jq -r '.status_code // "UNKNOWN"')
    echo "container $id: $code" >&2
    case "$code" in
      FINISHED) return 0 ;;
      ERROR|EXPIRED|PUBLISHED) return 1 ;;
    esac
    if [ "$i" -lt 5 ]; then sleep 60; fi
  done
  return 1
}

# Create a container from a JSON body and print its id (errors go to stderr)
create_container() {
  local res
  res=$(curl -sS -X POST "$GRAPH/$IG_USER_ID/media" \
    -H "Authorization: Bearer $ACCESS_TOKEN" \
    -H "Content-Type: application/json" \
    -d "$1")
  echo "$res" >&2
  echo "$res" | jq -er '.id'
}
```

> [!WARNING]
> Secrets typed on a command line can show up in shell history and process lists. Use a test app for manual runs.

---

### 4.1 Authorize (get a code)

| | |
|---|---|
| **Method** | `GET` (browser redirect) |
| **URL** | `https://www.instagram.com/oauth/authorize` |
| **Headers** | none |
| **Query params** | `client_id` (req), `redirect_uri` (req), `response_type=code` (req), `scope` (req; comma or URL-encoded space separated), `state` (opt), `force_reauth` (opt, boolean), `enable_fb_login` (opt, boolean, default `true`) |
| **Request** | Query string only |
| **Response** | 302 to `redirect_uri` with `code` (valid **1 hour**, single use) |
| **What it does** | User logs in and grants permissions |
| **Doc** | [business-login](https://developers.facebook.com/documentation/instagram-platform/instagram-api-with-instagram-login/business-login) |

Parameters (shown as JSON, sent as a query string):

```json
{
  "client_id": "<INSTAGRAM_APP_ID>",
  "redirect_uri": "https://your-domain.example/social-publisher/callback/instagram",
  "response_type": "code",
  "scope": "instagram_business_basic,instagram_business_content_publish",
  "state": "<RANDOM_PER_REQUEST_VALUE>"
}
```

Success and cancel redirects (query parameters shown as JSON). Success URLs end with `#_`, which is **not** part of the code.

```json
{ "code": "<AUTHORIZATION_CODE>", "state": "<SAME_STATE>" }
```

```json
{ "error": "access_denied", "error_reason": "user_denied", "error_description": "The user denied your request" }
```

```bash
export STATE=$(openssl rand -hex 16)
echo "Open in a browser:"
echo "https://www.instagram.com/oauth/authorize?client_id=$APP_ID&redirect_uri=$(jq -rn --arg v "$REDIRECT_URI" '$v|@uri')&response_type=code&scope=instagram_business_basic,instagram_business_content_publish&state=$STATE"
```

> [!NOTE]
> Docs conflict: the [reference page](https://developers.facebook.com/documentation/instagram-platform/reference/oauth-authorize) shows `api.instagram.com/oauth/authorize`; the business-login guide shows `www.instagram.com/oauth/authorize`. We follow the guide (it matches the dashboard Embed URL).
> Scopes `business_*` were replaced by `instagram_business_*` (old values deprecated 2025-01-27).

---

### 4.2 Exchange code for short-lived token

| | |
|---|---|
| **Method** | `POST` |
| **URL** | `https://api.instagram.com/oauth/access_token` |
| **Headers** | `Content-Type: multipart/form-data` (set by curl `--form-string`) |
| **Query params** | none |
| **Request** | Form fields `client_id`, `client_secret`, `grant_type`, `redirect_uri`, `code` (all required) |
| **Response** | `access_token` (1 hour), `user_id` (Instagram-scoped), `permissions` |
| **What it does** | Turns the code into a token. Server side only |
| **Doc** | [business-login](https://developers.facebook.com/documentation/instagram-platform/instagram-api-with-instagram-login/business-login) |

```json
{
  "client_id": "<INSTAGRAM_APP_ID>",
  "client_secret": "<INSTAGRAM_APP_SECRET>",
  "grant_type": "authorization_code",
  "redirect_uri": "https://your-domain.example/social-publisher/callback/instagram",
  "code": "<AUTHORIZATION_CODE_WITHOUT_#_>"
}
```

```json
{
  "data": [
    {
      "access_token": "<SHORT_LIVED_TOKEN>",
      "user_id": "<INSTAGRAM_SCOPED_USER_ID>",
      "permissions": "instagram_business_basic,instagram_business_content_publish"
    }
  ]
}
```

Rejected request (note: **not** the usual Graph error shape):

```json
{ "error_type": "OAuthException", "code": 400, "error_message": "Matching code was not found or was already used" }
```

```bash
CODE="<PASTE_CODE_FROM_REDIRECT>"
CODE="${CODE%#_}"
TOKEN_RESPONSE=$(curl -sS -X POST "https://api.instagram.com/oauth/access_token" \
  --form-string "client_id=$APP_ID" \
  --form-string "client_secret=$APP_SECRET" \
  --form-string "grant_type=authorization_code" \
  --form-string "redirect_uri=$REDIRECT_URI" \
  --form-string "code=$CODE")
export SHORT_TOKEN=$(echo "$TOKEN_RESPONSE" | jq -r '(.data[0] // .).access_token')
echo "$TOKEN_RESPONSE" | jq '(.data[0] // .) | {user_id, permissions}'
```

> [!IMPORTANT]
> The doc shows the result wrapped in a `data` array. Parse both wrapped and flat shapes, and verify the real shape in testing. Check `permissions` contains the publish scope: a user can grant less than requested.

---

### 4.3 Long-lived token

| | |
|---|---|
| **Method** | `GET` |
| **URL** | `https://graph.instagram.com/access_token` (unversioned in docs) |
| **Headers** | none documented |
| **Query params** | `grant_type=ig_exchange_token`, `client_secret`, `access_token` (short-lived, unexpired) |
| **Request** | Query string only |
| **Response** | `access_token`, `token_type`, `expires_in` (seconds, about 60 days) |
| **What it does** | Gets the 60-day token. Server side only |
| **Doc** | [access_token](https://developers.facebook.com/documentation/instagram-platform/reference/access_token) |

```json
{ "grant_type": "ig_exchange_token", "client_secret": "<INSTAGRAM_APP_SECRET>", "access_token": "<SHORT_LIVED_TOKEN>" }
```

```json
{ "access_token": "<LONG_LIVED_TOKEN>", "token_type": "bearer", "expires_in": 5183944 }
```

```bash
LONG_RESPONSE=$(curl -sS -G "https://graph.instagram.com/access_token" \
  --data-urlencode "grant_type=ig_exchange_token" \
  --data-urlencode "client_secret=$APP_SECRET" \
  --data-urlencode "access_token=$SHORT_TOKEN")
export ACCESS_TOKEN=$(echo "$LONG_RESPONSE" | jq -r '.access_token')
echo "$LONG_RESPONSE" | jq '{token_type, expires_in}'
```

---

### 4.4 Refresh the long-lived token

| | |
|---|---|
| **Method** | `GET` |
| **URL** | `https://graph.instagram.com/refresh_access_token` |
| **Headers** | none documented |
| **Query params** | `grant_type=ig_refresh_token`, `access_token` |
| **Request** | Query string only (no app secret) |
| **Response** | New `access_token`, `token_type`, `expires_in` |
| **What it does** | Valid for 60 days from the refresh |
| **Doc** | [refresh_access_token](https://developers.facebook.com/documentation/instagram-platform/reference/refresh_access_token) |

Conditions: token **at least 24 hours old**, **not expired**, user granted `instagram_business_basic`. An expired token cannot be refreshed; the user must log in again.

```json
{ "grant_type": "ig_refresh_token", "access_token": "<LONG_LIVED_TOKEN>" }
```

```json
{ "access_token": "<REFRESHED_TOKEN>", "token_type": "bearer", "expires_in": 5183944 }
```

```bash
REFRESHED=$(curl -sS -G "https://graph.instagram.com/refresh_access_token" \
  --data-urlencode "grant_type=ig_refresh_token" \
  --data-urlencode "access_token=$ACCESS_TOKEN")
NEW_TOKEN=$(echo "$REFRESHED" | jq -r '.access_token // empty')
if [ -n "$NEW_TOKEN" ]; then export ACCESS_TOKEN="$NEW_TOKEN"; fi
echo "$REFRESHED" | jq 'del(.access_token)'
```

> [!NOTE]
> No revoke or logout endpoint for Instagram User tokens was found in the pages read. "Disconnect" means deleting our stored token; the user can remove the app inside Instagram.

---

### 4.5 /me (account ID and username)

| | |
|---|---|
| **Method** | `GET` |
| **URL** | `https://graph.instagram.com/v27.0/me` |
| **Headers** | `Authorization: Bearer <token>` (or `access_token` query param) |
| **Query params** | `fields` |
| **Request** | Fields: `id`, `user_id`, `username`, `name`, `account_type` (`Business` or `Media_Creator`), `profile_picture_url`, `followers_count`, `follows_count`, `media_count` |
| **Response** | Requested fields |
| **What it does** | Identifies the connected account |
| **Doc** | [get-started](https://developers.facebook.com/documentation/instagram-platform/instagram-api-with-instagram-login/get-started) |

```json
{ "fields": "user_id,username,account_type" }
```

```json
{ "data": [ { "user_id": "<IG_USER_ID>", "username": "<USERNAME>" } ] }
```

```bash
ME=$(curl -sS -G "$GRAPH/me" \
  -H "Authorization: Bearer $ACCESS_TOKEN" \
  --data-urlencode "fields=user_id,username,account_type")
echo "$ME" | jq .
export IG_USER_ID=$(echo "$ME" | jq -r '(.data[0] // .).user_id')
```

> [!IMPORTANT]
> **Three different IDs.** `user_id` is the professional account ID (matches webhook `id`; equals the Unified Login account id). `id` is app-scoped. The token response `user_id` is described as Instagram-scoped. **Store `/me` `user_id`** and use it as `{ig-user-id}`. (Some reference pages call the path value an "app-scoped user ID"; this conflicts with get-started.) The response wrapper (`data` array vs flat) is shown only in get-started.

---

### 4.6 Content publishing limit

| | |
|---|---|
| **Method** | `GET` |
| **URL** | `.../v27.0/{ig-user-id}/content_publishing_limit` |
| **Headers** | `Authorization: Bearer <token>` |
| **Query params** | `fields` = `quota_usage`, `config` (default `quota_usage`); `since` (Unix time, not older than 24 h) |
| **Request** | Query string only |
| **Response** | `data[]` with `quota_usage`, `config.quota_total`, `config.quota_duration` |
| **What it does** | Shows quota consumed in the window |
| **Doc** | [content_publishing_limit](https://developers.facebook.com/documentation/instagram-platform/instagram-graph-api/reference/ig-user/content_publishing_limit) |

```json
{ "fields": "quota_usage,config" }
```

```json
{ "data": [ { "quota_usage": 2, "config": { "quota_total": 50, "quota_duration": 86400 } } ] }
```

```bash
curl -sS -G "$GRAPH/$IG_USER_ID/content_publishing_limit" \
  -H "Authorization: Bearer $ACCESS_TOKEN" \
  --data-urlencode "fields=quota_usage,config" | jq .
```

> [!WARNING]
> **50 or 100 posts per 24 h?** The publishing guide's rate-limit section says **100**; its carousel section, the `media_publish` reference and this reference (`quota_total` "currently 50") say **50**. **Read `config.quota_total` at runtime; assume 50 if unavailable.** The reference example also uses `graph.facebook.com` and an undocumented `rate_limit_settings` field, although its requirements table lists `graph.instagram.com` for Instagram Login.

---

### 4.7 Create image container

| | |
|---|---|
| **Method** | `POST` |
| **URL** | `.../v27.0/{ig-user-id}/media` |
| **Headers** | `Authorization: Bearer <token>`, `Content-Type: application/json` |
| **Query params** | none needed (the reference also shows everything as query params) |
| **Request** | `image_url` (req); `caption`, `alt_text`, `user_tags`, `location_id`, `collaborators`, `is_ai_generated` (opt) |
| **Response** | `{ "id": "<container-id>" }` |
| **What it does** | Meta fetches the JPEG and prepares it. **Nothing is posted yet** |
| **Doc** | [ig-user/media](https://developers.facebook.com/documentation/instagram-platform/instagram-graph-api/reference/ig-user/media) |

```json
{
  "image_url": "https://your-domain.example/media/photo.jpg",
  "caption": "Hello from the API #test",
  "alt_text": "Short description of the picture",
  "is_ai_generated": false,
  "user_tags": [ { "username": "<PUBLIC_USERNAME>", "x": 0.5, "y": 0.8 } ]
}
```

```json
{ "id": "<IG_CONTAINER_ID>" }
```

```bash
BODY=$(jq -n --arg u "$IMAGE_URL" --arg c "$CAPTION" --arg a "$ALT_TEXT" \
  '{image_url: $u, caption: $c, alt_text: $a}')
CONTAINER_ID=$(create_container "$BODY") && wait_container "$CONTAINER_ID" && echo "ready: $CONTAINER_ID"
```

Publish it with [4.13](#413-publish-the-container).

---

### 4.8 Create reel container

| | |
|---|---|
| **Method** | `POST` |
| **URL** | `.../v27.0/{ig-user-id}/media` |
| **Headers** | `Authorization: Bearer <token>`, `Content-Type: application/json` |
| **Query params** | none needed |
| **Request** | `media_type=REELS`, `video_url` (req); `caption`, `share_to_feed`, `cover_url`, `thumb_offset`, `audio_name`, `collaborators`, `user_tags` (usernames only), `location_id`, `trial_params`, `is_ai_generated` (opt) |
| **Response** | `{ "id": "<container-id>" }` |
| **What it does** | Starts asynchronous video ingestion |
| **Doc** | [content-publishing](https://developers.facebook.com/documentation/instagram-platform/content-publishing) |

```json
{
  "media_type": "REELS",
  "video_url": "https://your-domain.example/media/video.mp4",
  "caption": "Hello from the API #test",
  "share_to_feed": true,
  "cover_url": "https://your-domain.example/media/cover.jpg",
  "thumb_offset": 0
}
```

```json
{ "id": "<IG_CONTAINER_ID>" }
```

```bash
BODY=$(jq -n --arg v "$VIDEO_URL" --arg c "$CAPTION" --arg cover "$COVER_URL" \
  '{media_type: "REELS", video_url: $v, caption: $c, share_to_feed: true, cover_url: $cover}')
CONTAINER_ID=$(create_container "$BODY") && wait_container "$CONTAINER_ID" && echo "ready: $CONTAINER_ID"
```

- A published reel reads back as `media_type: VIDEO`. Reel detection uses `media_product_type`, which the IG Media reference marks **Facebook Login only**.
- If both `cover_url` and `thumb_offset` are sent, `cover_url` wins.
- **Trial reel** (shown to non-followers only): add `"trial_params": {"graduation_strategy": "MANUAL"}` or `"SS_PERFORMANCE"`.
- No separate "feed video" type is documented for single videos. Use `REELS`.
- **Facebook Login only:** Audio API (`audio_configuration`), caption poll / comment prompt, partnership label (`branded_content_sponsor_ids`, `is_paid_partnership`). Product tagging is not supported with Instagram Login.

---

### 4.9 Create story container

| | |
|---|---|
| **Method** | `POST` |
| **URL** | `.../v27.0/{ig-user-id}/media` |
| **Headers** | `Authorization: Bearer <token>`, `Content-Type: application/json` |
| **Query params** | none needed |
| **Request** | `media_type=STORIES` + exactly one of `image_url` / `video_url`; `user_tags` (`x`,`y` optional) |
| **Response** | `{ "id": "<container-id>" }` |
| **What it does** | Prepares a 24-hour story |
| **Doc** | [ig-user/media](https://developers.facebook.com/documentation/instagram-platform/instagram-graph-api/reference/ig-user/media) |

```json
{ "media_type": "STORIES", "image_url": "https://your-domain.example/media/photo.jpg" }
```

```json
{ "media_type": "STORIES", "video_url": "https://your-domain.example/media/video.mp4" }
```

```json
{ "id": "<IG_CONTAINER_ID>" }
```

```bash
# Image story. For video: '{media_type: "STORIES", video_url: $u}' with $VIDEO_URL
BODY=$(jq -n --arg u "$IMAGE_URL" '{media_type: "STORIES", image_url: $u}')
CONTAINER_ID=$(create_container "$BODY") && wait_container "$CONTAINER_ID" && echo "ready: $CONTAINER_ID"
```

> [!NOTE]
> No link, poll or location stickers (mentions without a sticker work). `collaborators` is not supported. `alt_text` is not supported. The docs do not say whether `caption` applies to stories.

---

### 4.10 Carousel child containers

| | |
|---|---|
| **Method** | `POST` (once per item) |
| **URL** | `.../v27.0/{ig-user-id}/media` |
| **Headers** | `Authorization: Bearer <token>`, `Content-Type: application/json` |
| **Query params** | none needed |
| **Request** | `is_carousel_item=true` + `image_url`, or `media_type=VIDEO` + `video_url`; `alt_text` (images), `user_tags` |
| **Response** | `{ "id": "<child-container-id>" }` |
| **What it does** | Prepares each slide |
| **Doc** | [content-publishing](https://developers.facebook.com/documentation/instagram-platform/content-publishing) |

```json
{ "is_carousel_item": true, "image_url": "https://your-domain.example/media/photo.jpg", "alt_text": "Slide one" }
```

```json
{ "is_carousel_item": true, "media_type": "VIDEO", "video_url": "https://your-domain.example/media/video.mp4" }
```

```json
{ "id": "<CHILD_CONTAINER_ID>" }
```

Children must **not** carry `caption`, `location_id`, `is_ai_generated` or caption add-ons. Reels cannot be carousel items.

```bash
CHILD_1=$(create_container "$(jq -n --arg u "$IMAGE_URL" '{is_carousel_item: true, image_url: $u}')")
CHILD_2=$(create_container "$(jq -n --arg u "$IMAGE_URL_2" '{is_carousel_item: true, image_url: $u}')")
# Video slide instead:
# CHILD_2=$(create_container "$(jq -n --arg u "$VIDEO_URL" '{is_carousel_item: true, media_type: "VIDEO", video_url: $u}')")
wait_container "$CHILD_1" && wait_container "$CHILD_2" && echo "children ready"
```

---

### 4.11 Carousel parent container

| | |
|---|---|
| **Method** | `POST` |
| **URL** | `.../v27.0/{ig-user-id}/media` |
| **Headers** | `Authorization: Bearer <token>`, `Content-Type: application/json` |
| **Query params** | none needed |
| **Request** | `media_type=CAROUSEL`, `children` (req); `caption`, `collaborators`, `location_id`, `is_ai_generated` (opt) |
| **Response** | `{ "id": "<carousel-container-id>" }` |
| **What it does** | Groups up to 20 children into one post (counts as 1 post) |
| **Doc** | [content-publishing](https://developers.facebook.com/documentation/instagram-platform/content-publishing) |

```json
{
  "media_type": "CAROUSEL",
  "children": "<CHILD_CONTAINER_ID_1>,<CHILD_CONTAINER_ID_2>",
  "caption": "Hello from the API #test"
}
```

```json
{ "id": "<IG_CAROUSEL_CONTAINER_ID>" }
```

```bash
BODY=$(jq -n --arg kids "$CHILD_1,$CHILD_2" --arg c "$CAPTION" \
  '{media_type: "CAROUSEL", children: $kids, caption: $c}')
CONTAINER_ID=$(create_container "$BODY") && wait_container "$CONTAINER_ID" && echo "ready: $CONTAINER_ID"
```

> [!WARNING]
> **Item count conflict:** guide and reference say up to **20**; error `2207028` says 2 to **10**. Test before offering more than 10. All images are cropped to the **first** item's aspect ratio (default 1:1). The docs show `children` as a comma-separated string (guide) and as an array (resumable page).

---

### 4.12 Container status

| | |
|---|---|
| **Method** | `GET` |
| **URL** | `.../v27.0/{container-id}` |
| **Headers** | `Authorization: Bearer <token>` |
| **Query params** | `fields` = `id`, `status_code`, `status`, `copyright_check_status` |
| **Request** | Query string only |
| **Response** | Requested fields |
| **What it does** | Says whether the container can be published |
| **Doc** | [ig-container](https://developers.facebook.com/documentation/instagram-platform/instagram-graph-api/reference/ig-container) |

```json
{ "fields": "status_code,status" }
```

```json
{ "id": "<IG_CONTAINER_ID>", "status_code": "FINISHED" }
```

| `status_code` | Meaning | Action |
|---|---|---|
| `IN_PROGRESS` | Still processing | Poll again (once a minute, max 5 minutes) |
| `FINISHED` | Ready | Publish |
| `PUBLISHED` | Already published | **Do not publish again** |
| `ERROR` | Failed; `status` holds the error subcode | Map subcode, create a new container |
| `EXPIRED` | Not published within 24 h | Create a new container |

```bash
curl -sS -G "$GRAPH/$CONTAINER_ID" \
  -H "Authorization: Bearer $ACCESS_TOKEN" \
  --data-urlencode "fields=status_code,status,copyright_check_status" | jq .
```

---

### 4.13 Publish the container

| | |
|---|---|
| **Method** | `POST` |
| **URL** | `.../v27.0/{ig-user-id}/media_publish` |
| **Headers** | `Authorization: Bearer <token>`, `Content-Type: application/json` |
| **Query params** | none needed (`creation_id` may be a query param) |
| **Request** | `creation_id` (req) |
| **Response** | `id` (media ID); optional `config_issue`, `caption_add_on_attachment_status` |
| **What it does** | **Makes the post live.** Counts against the quota |
| **Doc** | [media_publish](https://developers.facebook.com/documentation/instagram-platform/instagram-graph-api/reference/ig-user/media_publish) |

```json
{ "creation_id": "<IG_CONTAINER_ID>" }
```

```json
{ "id": "<IG_MEDIA_ID>" }
```

Partial success (the post **is** live):

```json
{ "id": "<IG_MEDIA_ID>", "config_issue": "CAPTION_NOT_ATTACHED" }
```

`config_issue`: `CAPTION_NOT_ATTACHED` or `USER_TAGGING_FAILURE`. `caption_add_on_attachment_status`: `POLL_CREATION_FAILURE` or `PROMPT_CREATION_FAILURE`.

```bash
PUBLISH_RESPONSE=$(curl -sS -X POST "$GRAPH/$IG_USER_ID/media_publish" \
  -H "Authorization: Bearer $ACCESS_TOKEN" \
  -H "Content-Type: application/json" \
  -d "$(jq -n --arg id "$CONTAINER_ID" '{creation_id: $id}')")
echo "$PUBLISH_RESPONSE" | jq .
export MEDIA_ID=$(echo "$PUBLISH_RESPONSE" | jq -r '.id // empty')
```

---

### 4.14 Get media and permalink

| | |
|---|---|
| **Method** | `GET` |
| **URL** | `.../v27.0/{media-id}` (slides: `.../{media-id}/children`) |
| **Headers** | `Authorization: Bearer <token>` |
| **Query params** | `fields` |
| **Request** | Useful fields: `id`, `permalink`, `shortcode`, `media_type` (`IMAGE`, `VIDEO`, `CAROUSEL_ALBUM`), `media_url`, `thumbnail_url`, `timestamp`, `username`, `owner`, `alt_text`, `is_comment_enabled`, `is_ai_generated`, `is_shared_to_feed`, `like_count`, `comments_count` |
| **Response** | Requested fields |
| **What it does** | Confirms the post and gets its link |
| **Doc** | [IG Media](https://developers.facebook.com/documentation/instagram-platform/reference/instagram-media) |

```json
{ "fields": "id,permalink,media_type,timestamp" }
```

```json
{
  "id": "<IG_MEDIA_ID>",
  "permalink": "<PERMANENT_URL>",
  "media_type": "IMAGE",
  "timestamp": "2026-12-15T10:00:00+0000"
}
```

```bash
curl -sS -G "$GRAPH/$MEDIA_ID" \
  -H "Authorization: Bearer $ACCESS_TOKEN" \
  --data-urlencode "fields=id,permalink,media_type,timestamp" | jq .
```

> [!NOTE]
> `media_url` can be **omitted** (copyrighted or licensed audio). Treat it as optional. `permalink` is not available on carousel children. The reference marks `caption` and `media_product_type` as **Facebook Login only**.

---

### 4.15 List published media

| | |
|---|---|
| **Method** | `GET` |
| **URL** | `.../v27.0/{ig-user-id}/media` (stories: `.../{ig-user-id}/stories`) |
| **Headers** | `Authorization: Bearer <token>` |
| **Query params** | `fields`, `since`, `until`, paging cursors |
| **Request** | Query string only |
| **Response** | `data[]`, `paging` |
| **What it does** | Lists up to 10,000 recent media (stories are separate and last 24 h) |
| **Doc** | [ig-user/media](https://developers.facebook.com/documentation/instagram-platform/instagram-graph-api/reference/ig-user/media) |

```json
{ "fields": "id,permalink,timestamp" }
```

```json
{
  "data": [ { "id": "<IG_MEDIA_ID>" } ],
  "paging": { "cursors": { "before": "<CURSOR>", "after": "<CURSOR>" } }
}
```

```bash
curl -sS -G "$GRAPH/$IG_USER_ID/media" \
  -H "Authorization: Bearer $ACCESS_TOKEN" \
  --data-urlencode "fields=id,permalink,timestamp" | jq .
```

---

### 4.16 Delete media (Facebook Login only)

| | |
|---|---|
| **Method** | `DELETE` |
| **URL** | `https://graph.facebook.com/v27.0/{media-id}` |
| **Headers** | `Authorization: Bearer <facebook-user-token>` |
| **Query params** | `access_token` (documented form) |
| **Request** | none |
| **Response** | `success`, `deleted_id` |
| **What it does** | Deletes non-ad posts, stories, reels, whole carousels (not single slides) |
| **Doc** | [IG Media: Deleting](https://developers.facebook.com/documentation/instagram-platform/reference/instagram-media) |

```json
{ "access_token": "<FACEBOOK_USER_TOKEN>" }
```

```json
{ "success": true, "deleted_id": "<IG_MEDIA_ID>" }
```

```bash
FB_ACCESS_TOKEN="<FACEBOOK_USER_TOKEN_with_instagram_manage_contents>"
curl -sS -X DELETE "https://graph.facebook.com/$API_VERSION/$MEDIA_ID" \
  -H "Authorization: Bearer $FB_ACCESS_TOKEN" | jq .
```

> [!WARNING]
> **With Instagram Login we cannot delete**, and no setup offers editing a caption or media after publishing. The docs' request syntax says `POST` while the heading and example say `DELETE`. Unsupported types return error subcode `2207073`.

---

### 4.17 Update media: comments on or off

The only documented update to published media.

| | |
|---|---|
| **Method** | `POST` |
| **URL** | `.../v27.0/{media-id}` |
| **Headers** | `Authorization: Bearer <token>` |
| **Query params** | `comment_enabled` = `true` or `false` |
| **Request** | Query string only |
| **Response** | `success` |
| **What it does** | Enables or disables comments (not for live video) |
| **Doc** | [IG Media: Updating](https://developers.facebook.com/documentation/instagram-platform/reference/instagram-media) |

```json
{ "comment_enabled": false }
```

```json
{ "success": true }
```

```bash
curl -sS -X POST "$GRAPH/$MEDIA_ID?comment_enabled=false" \
  -H "Authorization: Bearer $ACCESS_TOKEN" | jq .
```

Related comment APIs (only if we add "first comment"; same `comments` permission): `POST /{media-id}/comments?message=`, `GET /{media-id}/comments` (max 50 per query), `POST /{comment-id}/replies?message=`, `POST /{comment-id}?hide=true`, `DELETE /{comment-id}`.

---

### 4.18 Resumable upload (Facebook Login for Business only)

> [!CAUTION]
> Meta documents `rupload` as **available only for apps that implemented Facebook Login for Business**. **It does not apply to our Business Login for Instagram tokens.** Unified Login is built on Facebook Login for Business and is listed with `rupload.facebook.com`. The unreadable Instagram Login "Upload media" page (section 1) may contradict this; re-check before relying on either.

| Step | Method and URL | Headers | Request | Response |
|---|---|---|---|---|
| A. Session | `POST https://graph.facebook.com/v27.0/{ig-user-id}/media` | `Authorization: Bearer`, `Content-Type: application/json` | `upload_type=resumable`, `media_type` = `REELS`, `STORIES` or `VIDEO` (+`is_carousel_item`) | `id`, `uri` |
| B. Bytes | `POST https://rupload.facebook.com/ig-api-upload/v27.0/{container-id}` | `Authorization: OAuth <token>`, `offset`, `file_size` | Raw file body | `success`, `message` |
| B (alt) | same | `Authorization: OAuth <token>`, `file_url` | no body | `success`, `message` |
| C. Status | `GET https://graph.facebook.com/v27.0/{container-id}` | `Authorization: OAuth <token>` | `fields=id,status,status_code,video_status` | see below |
| D. Publish | `POST https://graph.facebook.com/v27.0/{ig-user-id}/media_publish` | `Authorization: OAuth <token>` | `creation_id` | `id` |

| | |
|---|---|
| **Query params** | Step C: `fields`. Others: none |
| **What it does** | Pushes video bytes to Meta, resumable after network failure. Video only |
| **Doc** | [resumable-uploads](https://developers.facebook.com/documentation/instagram-platform/content-publishing/resumable-uploads) |

Reels optional fields in step A: `audio_name`, `caption`, `collaborators`, `cover_url`, `is_ai_generated`, `location_id`, `thumb_offset`, `user_tags`. The page says other parameters are not supported.

```json
{ "media_type": "REELS", "upload_type": "resumable", "caption": "Hello from the API #test" }
```

```json
{
  "id": "<IG_CONTAINER_ID>",
  "uri": "https://rupload.facebook.com/ig-api-upload/v27.0/<IG_CONTAINER_ID>"
}
```

```json
{ "success": true, "message": "Upload successful." }
```

```json
{ "debug_info": { "retriable": false, "type": "ProcessingFailedError", "message": "<DETAILS>" } }
```

```json
{
  "id": "<IG_CONTAINER_ID>",
  "status_code": "IN_PROGRESS",
  "video_status": {
    "uploading_phase": { "status": "in_progress", "bytes_transferred": 50002 },
    "processing_phase": { "status": "not_started" }
  }
}
```

```bash
# Needs a Facebook Login for Business token and the matching account id
FB_ACCESS_TOKEN="<FACEBOOK_LOGIN_TOKEN>"
FB_IG_USER_ID="<IG_ACCOUNT_ID>"
VIDEO_FILE="./video.mp4"
FB_GRAPH="https://graph.facebook.com/$API_VERSION"
FILE_SIZE=$(wc -c < "$VIDEO_FILE" | tr -d ' ')

SESSION=$(curl -sS -X POST "$FB_GRAPH/$FB_IG_USER_ID/media" \
  -H "Authorization: Bearer $FB_ACCESS_TOKEN" \
  -H "Content-Type: application/json" \
  -d "$(jq -n --arg c "$CAPTION" '{media_type: "REELS", upload_type: "resumable", caption: $c}')")
FB_CONTAINER_ID=$(echo "$SESSION" | jq -r '.id')
UPLOAD_URI=$(echo "$SESSION" | jq -r '.uri')

curl -sS -X POST "$UPLOAD_URI" \
  -H "Authorization: OAuth $FB_ACCESS_TOKEN" \
  -H "offset: 0" \
  -H "file_size: $FILE_SIZE" \
  --data-binary "@$VIDEO_FILE" | jq .

for i in 1 2 3 4 5; do
  ST=$(curl -sS -G "$FB_GRAPH/$FB_CONTAINER_ID" \
    -H "Authorization: OAuth $FB_ACCESS_TOKEN" \
    --data-urlencode "fields=id,status,status_code,video_status")
  echo "$ST" | jq .
  CODE_NOW=$(echo "$ST" | jq -r '.status_code')
  if [ "$CODE_NOW" != "IN_PROGRESS" ]; then break; fi
  sleep 60
done

if [ "$CODE_NOW" = "FINISHED" ]; then
  curl -sS -X POST "$FB_GRAPH/$FB_IG_USER_ID/media_publish" \
    -H "Authorization: OAuth $FB_ACCESS_TOKEN" \
    --data-urlencode "creation_id=$FB_CONTAINER_ID" | jq .
fi
```

**Resume** after a break: read `bytes_transferred` and upload again from that `offset`. Meta does not show the resume request itself; sending only the remaining bytes with the total `file_size` is our assumption, so test it:

```bash
OFFSET=$(curl -sS -G "$FB_GRAPH/$FB_CONTAINER_ID" \
  -H "Authorization: OAuth $FB_ACCESS_TOKEN" \
  --data-urlencode "fields=video_status" | jq -r '.video_status.uploading_phase.bytes_transferred // 0')
tail -c +"$((OFFSET + 1))" "$VIDEO_FILE" | curl -sS -X POST "$UPLOAD_URI" \
  -H "Authorization: OAuth $FB_ACCESS_TOKEN" \
  -H "offset: $OFFSET" \
  -H "file_size: $FILE_SIZE" \
  --data-binary @- | jq .
```

---

### 4.19 Alternate flow A: Unified Login

Use this if the app cannot enable Instagram Login. Publishing calls (4.6 to 4.15, 4.17) keep the same bodies on `graph.facebook.com`.

**Differences:** Meta app ID and secret (not Instagram's); `config_id` instead of `scope`; no `/me` for the account; token expiry set by the configuration; app must be owned by a business portfolio; webhooks reconfigured; existing users must connect again.

| Step | Method | URL | Query params | Headers | Response | What it does |
|---|---|---|---|---|---|---|
| Authorize | GET | `https://www.facebook.com/dialog/oauth` | `client_id`, `config_id`, `redirect_uri`, `response_type=code`, `display`, `prompt=login`, `state` | none | redirect with `code` | Login, pick portfolio and account |
| Token | GET | `https://graph.facebook.com/v27.0/oauth/access_token` | `client_id`, `client_secret`, `code`, `redirect_uri` | none | `access_token` | Code exchange |
| Business ID | GET | `https://graph.facebook.com/v27.0/me` | `fields=client_business_id` | `Authorization: Bearer` | `client_business_id`, `id` | Needed for token management |
| Accounts | GET | `https://graph.facebook.com/v27.0/me/assigned_instagram_accounts` | `fields=id,username` | `Authorization: Bearer` | `data[]` | One token can cover several accounts |
| Manage token | POST | `https://graph.facebook.com/v27.0/{client-business-id}/system_user_access_tokens` | `access_token`, `appsecret_proof`, `fetch_only`, `system_user_id`, `set_token_expires_in_60_days`, `asset`, `scope` | none | `access_token` | Fetch or generate a token (needs `business_management`) |

**Doc links:** [get started](https://developers.facebook.com/documentation/instagram-platform/instagram-api-with-unified-login/get-started), [authentication](https://developers.facebook.com/documentation/instagram-platform/instagram-api-with-unified-login/authentication), [token management](https://developers.facebook.com/documentation/facebook-login/facebook-login-for-business). None of these calls take a JSON request body; inputs are the query parameters above. Responses (token exchange, then business ID and accounts):

```json
{ "access_token": "<BUSINESS_INTEGRATION_SYSTEM_USER_TOKEN>" }
```

```json
{ "client_business_id": "<CLIENT_BUSINESS_ID>", "id": "<APP_SCOPED_ID>" }
```

```json
{ "data": [ { "id": "<INSTAGRAM_ACCOUNT_ID>", "username": "<USERNAME>" } ] }
```

```bash
META_APP_ID="<META_APP_ID>"
META_APP_SECRET="<META_APP_SECRET>"
CONFIG_ID="<CONFIG_ID>"
echo "Open: https://www.facebook.com/dialog/oauth?client_id=$META_APP_ID&config_id=$CONFIG_ID&redirect_uri=$(jq -rn --arg v "$REDIRECT_URI" '$v|@uri')&response_type=code&prompt=login&state=$(openssl rand -hex 16)"

CODE="<PASTE_CODE>"
UL_TOKEN=$(curl -sS -G "https://graph.facebook.com/$API_VERSION/oauth/access_token" \
  --data-urlencode "client_id=$META_APP_ID" \
  --data-urlencode "client_secret=$META_APP_SECRET" \
  --data-urlencode "redirect_uri=$REDIRECT_URI" \
  --data-urlencode "code=$CODE" | jq -r '.access_token')

curl -sS -G "https://graph.facebook.com/$API_VERSION/me" \
  -H "Authorization: Bearer $UL_TOKEN" \
  --data-urlencode "fields=client_business_id" | jq .
curl -sS -G "https://graph.facebook.com/$API_VERSION/me/assigned_instagram_accounts" \
  -H "Authorization: Bearer $UL_TOKEN" \
  --data-urlencode "fields=id,username" | jq .

# To reuse the publishing blocks above with this flow:
# export GRAPH="https://graph.facebook.com/$API_VERSION"; export ACCESS_TOKEN="$UL_TOKEN"; export IG_USER_ID="<INSTAGRAM_ACCOUNT_ID>"
```

- Token stops working if the client removes the app or moves the account to another portfolio: stop retrying and ask them to reconnect.
- Store tokens in a **variable-length** column with no fixed maximum, plus business ID, account IDs and `config_id`.
- The Unified Login token example omits `redirect_uri`; the manual-flow page says it is required.

### 4.20 Alternate flow B: Facebook Login for Business (Page-linked)

**Differences:** account must be linked to a **Facebook Page**; user needs `MANAGE` or `CREATE_CONTENT` on it; Meta app ID and secret; permissions `instagram_basic`, `instagram_content_publish`, `pages_read_engagement`, `pages_show_list` (plus `ads_management` / `ads_read` if the Page role came through Business Manager); enables `rupload`, delete, audio, product tagging. PPA and Page two-factor rules apply.

| Step | Method | URL | Query params | Headers | Response | What it does |
|---|---|---|---|---|---|---|
| Authorize | GET | `https://www.facebook.com/v27.0/dialog/oauth` | `client_id`, `redirect_uri`, `scope`, `response_type`, `display=page`, `extras={"setup":{"channel":"IG_API_ONBOARDING"}}` | none | redirect | Login and onboarding |
| Code exchange | GET | `.../v27.0/oauth/access_token` | `client_id`, `client_secret`, `redirect_uri`, `code` | none | `access_token`, `token_type`, `expires_in` | For `response_type=code` |
| Long-lived | GET | `.../v27.0/oauth/access_token` | `grant_type=fb_exchange_token`, `client_id`, `client_secret`, `fb_exchange_token` | none | about 60 days | No refresh endpoint like 4.4 |
| Pages | GET | `.../v27.0/me/accounts` | `fields=id,name,access_token,instagram_business_account` | `Authorization: Bearer` | `data[]` | Find the Instagram account |

**Doc links:** [Instagram onboarding](https://developers.facebook.com/documentation/instagram-platform/instagram-api-with-facebook-login/business-login-for-instagram), [manual flow](https://developers.facebook.com/documentation/facebook-login/guides/advanced/manual-flow), [long-lived tokens](https://developers.facebook.com/documentation/facebook-login/guides/access-tokens/get-long-lived). Inputs are query parameters only. Token responses:

```json
{ "access_token": "<FB_USER_TOKEN>", "token_type": "bearer", "expires_in": 5183944 }
```

The Instagram onboarding page uses `response_type=token` (token in the URL fragment, which a server never receives). Our server must use the **code** flow from the manual-flow page; the docs do not show `code` combined with the onboarding `extras`, so test it.

```json
{
  "data": [
    {
      "id": "<PAGE_ID>",
      "name": "<PAGE_NAME>",
      "access_token": "<PAGE_TOKEN>",
      "instagram_business_account": { "id": "<IG_ACCOUNT_ID>" }
    }
  ]
}
```

```bash
META_APP_ID="<META_APP_ID>"
META_APP_SECRET="<META_APP_SECRET>"
FB_SCOPE="instagram_basic,instagram_content_publish,pages_show_list,pages_read_engagement"
echo "Open: https://www.facebook.com/$API_VERSION/dialog/oauth?client_id=$META_APP_ID&redirect_uri=$(jq -rn --arg v "$REDIRECT_URI" '$v|@uri')&response_type=code&scope=$FB_SCOPE&state=$(openssl rand -hex 16)"

CODE="<PASTE_CODE>"
FB_SHORT=$(curl -sS -G "https://graph.facebook.com/$API_VERSION/oauth/access_token" \
  --data-urlencode "client_id=$META_APP_ID" \
  --data-urlencode "client_secret=$META_APP_SECRET" \
  --data-urlencode "redirect_uri=$REDIRECT_URI" \
  --data-urlencode "code=$CODE" | jq -r '.access_token')
FB_ACCESS_TOKEN=$(curl -sS -G "https://graph.facebook.com/$API_VERSION/oauth/access_token" \
  --data-urlencode "grant_type=fb_exchange_token" \
  --data-urlencode "client_id=$META_APP_ID" \
  --data-urlencode "client_secret=$META_APP_SECRET" \
  --data-urlencode "fb_exchange_token=$FB_SHORT" | jq -r '.access_token')
curl -sS -G "https://graph.facebook.com/$API_VERSION/me/accounts" \
  -H "Authorization: Bearer $FB_ACCESS_TOKEN" \
  --data-urlencode "fields=id,name,access_token,instagram_business_account" | jq 'del(.data[].access_token)'
```

> [!NOTE]
> Docs conflict on token type: the publishing guide lists a **Page** token for this setup; the reference pages list a **User** token.

### 4.21 Webhooks (brief)

Webhooks report comments, mentions, messages and story insights. **No publish-status or container-status webhook field is listed**, so publishing relies on polling.

| | |
|---|---|
| **Method** | `GET` (Meta verifies our URL), `POST` (events), `POST` (subscribe account) |
| **URL** | Our HTTPS callback; `https://graph.instagram.com/v27.0/{ig-user-id}/subscribed_apps` |
| **Headers** | Events carry `X-Hub-Signature-256: sha256=<hmac with app secret>` |
| **Query params** | Verify: `hub.mode`, `hub.challenge`, `hub.verify_token`. Subscribe: `subscribed_fields`, `access_token` |
| **Request / Response** | Echo `hub.challenge`; answer events `200` |
| **What it does** | Push notifications; retried for up to 36 h, so deduplicate |
| **Doc** | [webhooks setup](https://developers.facebook.com/documentation/instagram-platform/webhooks/setup) |

```json
{ "subscribed_fields": "comments,mentions" }
```

```json
{ "success": true }
```

```bash
curl -sS -X POST "$GRAPH/$IG_USER_ID/subscribed_apps" \
  -H "Authorization: Bearer $ACCESS_TOKEN" \
  --data-urlencode "subscribed_fields=comments" | jq .
```

Requires app **Live**, Advanced Access (Instagram Login) and business verification; private accounts get no comment or mention notifications. The fields matrix says `mentions` arrive inside `comments` for Instagram Login. The docs' example sends these as query params with `access_token`.

---

## 5. Input limits

### 5.1 Request fields (container creation)

| Field | Type | Required | Max / range | Allowed values / notes |
|---|---|---|---|---|
| `access_token` | string | Yes (or Bearer header) | length not fixed | |
| `image_url` | URL | Images | public URL | ASCII URL strongly recommended |
| `video_url` | URL | Videos, reels | public URL | ASCII URL strongly recommended |
| `media_type` | string | Carousel, story, reel | | `CAROUSEL`, `REELS`, `STORIES`; `VIDEO` for video carousel items / resumable |
| `is_carousel_item` | boolean | Children | | `true` |
| `children` | list of container IDs | Carousel | 20 (error text says 2 to 10) | images and videos, no reels |
| `caption` | string | No | **2200 chars, 30 hashtags, 20 @mentions** | Not on carousel children. Mentioned users are notified |
| `alt_text` | string | No | **1000 chars** | Image posts and image carousel items only |
| `user_tags` | array of objects | No | 20 `@` tags | `username` (req, public); `x`,`y` floats 0.0 to 1.0 (req images, opt stories, not for video) |
| `location_id` | string | No | | Facebook Page ID that has location data; not on children. Finding it uses the Pages Search API; docs do not say how with an Instagram token |
| `collaborators` | list of usernames | No | **3** | Feed image, reels, carousels; not stories. The overview marks collaborators Facebook Login only; the media reference does not |
| `cover_url` | URL | No | JPEG, 8 MB | Reels only; overrides `thumb_offset` |
| `thumb_offset` | integer (ms) | No | 0 to less than duration | Default 0 |
| `share_to_feed` | boolean | No | | Reels only; does not guarantee Reels tab placement |
| `audio_name` | string | No | not documented | Reels only; can be renamed once |
| `trial_params` | object | No | | `graduation_strategy`: `MANUAL`, `SS_PERFORMANCE`; reels only |
| `upload_type` | string | No | | `resumable` (Facebook Login for Business) |
| `is_ai_generated` | boolean | No | | Not on carousel children |
| `product_tags` | array | No | 5 | Not with Instagram Login |
| `branded_content_sponsor_ids` | array | No | 2 | Facebook Login only |
| `is_paid_partnership` | boolean | No | | Facebook Login only |
| `poll_attachment` | object | No | 2 to 4 options, 1 to 25 chars each, 200 serialized | Facebook Login only; needs caption |
| `is_poll_duration_extended` | boolean | No | | With `poll_attachment` |
| `is_comment_prompt_used` | boolean | No | | Facebook Login only; needs caption; not with poll |
| `audio_configuration` | object | No | volumes 1 to 100 (default 100) | `audio_id` (req), `audio_volume`, `video_volume`; Audio API, Facebook Login |
| `creation_id` | string | Publish | | Container ID |

Not supported: shopping tags, filters, story stickers, scheduling (no schedule parameter is documented), music tagging except original audio.

### 5.2 Media specifications

| Spec | Feed image | Reel | Story image | Story video |
|---|---|---|---|---|
| Format | **JPEG only** (no PNG, MPO, JPS) | MOV or MP4 | JPEG | MOV or MP4 |
| File size | **8 MB** | **300 MB** | 8 MB | **100 MB** |
| Aspect ratio | 4:5 to 1.91:1 | 0.01:1 to 10:1 (9:16 advised) | 9:16 advised | 0.1:1 to 10:1 (9:16 advised) |
| Width | 320 to 1440 px (scaled into range) | max 1920 px | not stated | max 1920 px |
| Duration | n/a | **3 s to 15 min** | n/a | **3 to 60 s** |
| Colour | sRGB (others converted) | 4:2:0 | sRGB | 4:2:0 |
| Video codec | n/a | H264 or HEVC, progressive, closed GOP | n/a | same |
| Frame rate | n/a | 23 to 60 FPS | n/a | 23 to 60 FPS |
| Video bitrate | n/a | VBR, 25 Mbps max | n/a | same |
| Audio | n/a | AAC, up to 48 kHz, mono/stereo, 128 kbps | n/a | same |
| Container | n/a | no edit lists, `moov` atom at front | n/a | same |

- **Reel cover:** JPEG, 8 MB, sRGB; non-9:16 is centre-cropped (1:1 in feed).
- **Carousel:** images follow the image specs and are cropped to the first item. Separate specs for carousel **videos** are **not documented**.

---

## 6. Errors, rate limits, retries

### 6.1 Error shape

```json
{
  "error": {
    "message": "The image size is too large.",
    "type": "OAuthException",
    "code": 36000,
    "error_subcode": 2207004,
    "is_transient": false,
    "error_user_title": "Image size too large",
    "error_user_msg": "The image is too large to download. It should be less than 8 MiB.",
    "fbtrace_id": "<TRACE_ID>"
  }
}
```

Token exchange (4.2) uses `error_type` / `code` / `error_message`; `rupload` uses `debug_info`. Log `fbtrace_id`, never tokens.

### 6.2 Publishing errors

All HTTP 400.

| Subcode | Code | Meaning | What to do |
|---|---|---|---|
| 2207001 | -1 | Instagram server error | Retry |
| 2207003 | -2 | Media download timed out | Retry; check storage speed |
| 2207004 | 36000 | Image over 8 MiB | Fix input |
| 2207005 | 36001 | Unsupported image format | Use JPEG |
| 2207006 | 24 | Media not found (permission or expired token) | Check token; new container |
| 2207008 | 24 | Container missing or expired | Retry 1 to 2 times within 30 s to 2 min, then new container |
| 2207009 | 36003 | Aspect ratio not allowed | Fix input |
| 2207010 | 36004 | Caption too long | Fix input |
| 2207020 | -2 | Media expired | New container |
| 2207023 | 100 | Unknown media type | Fix request |
| 2207026 | 352 | Unsupported video format | Use MP4 or MOV per spec |
| 2207027 | 9007 | Media not ready | Poll until `FINISHED` |
| 2207028 | 100 | Wrong carousel item count | Fix input |
| 2207032 | -1 | Container creation failed | Re-create |
| 2207035 | 100 | x/y given for video tags | Remove |
| 2207036 | 100 | x/y missing for photo product tags | Add |
| 2207037 | 100 | Invalid product tag | Fix |
| 2207040 | 100 | Too many @ tags (20) | Fix input |
| 2207042 | 9 | Daily publishing limit reached | Defer to next window |
| 2207050 | 25 | Account restricted or checkpointed | Ask user to sign in to Instagram |
| 2207051 | 4 | Suspected spam | Stop; do not retry; tell user |
| 2207052 | 9004 | Cannot fetch media URL | Check URL is public and valid |
| 2207053 | -1 | Unknown upload error (video) | New container |
| 2207057 | 1 | `thumb_offset` out of range | Fix input |
| 2207073 | -1 | Delete: media type not supported | n/a |

Partnership-ad errors use `INSTAGRAM_PLATFORM_API__PERMISSION` / `__INVALID_PARAM`; Audio API subcodes 9050 to 9064 are on the error page.

### 6.3 Auth, permission and throttling codes (Graph API)

| Code | Meaning | What to do |
|---|---|---|
| 1, 2 | Temporary API problem | Retry with backoff |
| 4 | App rate limit | Back off |
| 10, 200-299 | Permission missing or removed | Reconnect with scopes |
| 17 | User rate limit | Back off |
| 32 | Page rate limit | Back off |
| 190 (subcodes 463, 467) | Token expired or invalid | Mark disconnected, re-login |
| 368 | Temporarily blocked for policy | Stop |
| 506 | Duplicate post | Change content; do not retry |
| 613 | Custom rate limit | Back off |
| 80002 | Instagram Business Use Case limit | Wait `estimated_time_to_regain_access` |

### 6.4 Limits

| Limit | Value |
|---|---|
| Published posts per account per 24 h (moving) | **50 or 100** (docs conflict, see 4.6); carousel = 1 |
| Containers per account per rolling 24 h | **400** |
| Container lifetime | 24 h |
| Status polling | once a minute, max 5 minutes (recommendation) |
| API calls per app + user pair, 24 h | `4800 x impressions` of that account in the last 24 h. No minimum for a zero-impression account is documented |
| Usage headers | `X-Business-Use-Case-Usage` (percent used, minutes to regain); `X-App-Usage` |

### 6.5 Retry rules

*Documented by Meta:* follow the per-subcode actions above; stop calling once throttled (more calls lengthen the block); honour `estimated_time_to_regain_access`; for `rupload` use `debug_info.retriable`.

*Our recommendation:*

| Operation | Retry policy |
|---|---|
| GET calls | Exponential backoff with jitter on network errors, 5xx, `is_transient: true` |
| Create container | Safe to repeat (nothing is posted), but counts toward 400/day |
| **`media_publish`** | **Never blind-retry.** After a timeout or unclear error, first read the container: `PUBLISHED` means done |
| Input errors | Fail fast and show `error_user_msg` |
| Auth errors | No retry; require reconnect |

---

## 7. Concerns and design implications

### 7.1 Must decide

| # | Concern | Implication |
|---|---|---|
| 1 | New apps may not get Instagram Login | Confirm in the dashboard now. Keep the Instagram adapter's auth and host replaceable, or move to Unified Login while there are few users |
| 2 | Advanced Access + Business Verification | Long lead time; without it only role/tester accounts work |
| 3 | No delete (or edit) with Instagram Login | A publish is irreversible through our service. Do not promise "undo"; preview and confirm before publishing |
| 4 | Pull model needs a public URL | See 7.2 |
| 5 | Duplicate-post risk | See 7.3 |

### 7.2 Media by URL (different from file push)

- Instagram (our flow) **pulls** the file; we cannot send bytes. YouTube and LinkedIn are normally fed by **uploading bytes** from our server (see their files in this folder).
- So the service needs object storage (S3/R2) with a URL Meta can fetch with **no login**, HTTPS, ASCII characters.
- Recommendation: unguessable object key, short-lived signed URL, delete after the container is `FINISHED` or the post is published, plus a lifecycle rule for leftovers. The docs do not say whether signed URLs with query strings, redirects or range requests are handled: **test R2/S3 presigned URLs early**. Allow lifetime well beyond the 5-minute polling window.
- Validate **before** staging: JPEG only (transcode PNG/WebP/HEIC), size, ratio, duration, codec.

### 7.3 Containers, expiry, duplicates

- No idempotency key is documented, and a container does not return its media ID later.
- Persist a job state machine: `STAGED -> CONTAINER_CREATED(id) -> FINISHED -> PUBLISH_REQUESTED -> PUBLISHED(media_id)`. Write `PUBLISH_REQUESTED` **before** calling.
- On an unknown outcome: read the container. If `PUBLISHED`, find the media via 4.15 (match by time window) and mark it done. Never create a new container and publish blindly.
- Containers die after **24 h** and there is no documented native scheduling: our scheduler must keep the file and create the container **near publish time**.
- One worker per job (lock or unique constraint) so two instances cannot publish the same job.
- Publishing is **asynchronous** and can exceed an HTTP request timeout: run it in a background worker.
- Treat `config_issue` as success with a warning.

### 7.4 Tokens and security

- Encrypt tokens at rest; variable-length column; never log URLs carrying `access_token` or `client_secret` (4.3 and 4.4 put them in the query string by design).
- Refresh well before day 60 and after the first 24 h; a user idle past 60 days must log in again. Alert on refresh failure.
- Validate `state`; strip `#_`; handle `error=access_denied`; verify granted `permissions`.
- Implement the deauthorize and data deletion callbacks before App Review.
- Optional hardening for `graph.facebook.com` calls: `appsecret_proof` = HMAC-SHA256(token, app secret). Not documented for `graph.instagram.com`.
- Pin the API version in configuration and review it with each Graph release (`v27.0` dated 2026-11-04; versions expire).

### 7.5 Product rules to surface to users

- Professional account required; personal accounts cannot publish.
- A linked Page that needs **Page Publishing Authorization** blocks publishing until completed.
- Images outside 4:5 to 1.91:1 are rejected; carousels are cropped to the first image.
- Posts with music from Instagram's library cannot be added through our flow.

### 7.6 Open items to verify by testing

| Item | Why |
|---|---|
| Instagram Login available for our app | Migration guide vs create-app pages |
| Daily quota 50 vs 100 | Read `quota_total` |
| Carousel maximum 10 vs 20 | Docs vs error text |
| Token and `/me` response shape (`data` wrapper) | Docs show wrapped |
| `collaborators`, `location_id` with Instagram tokens | Unclear or conflicting |
| Instagram Login resumable upload | Page had no content |
| Presigned S3/R2 URLs accepted | Not documented |
