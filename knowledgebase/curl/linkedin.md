# LinkedIn API reference for social-publisher

> Scope: every LinkedIn API the service needs to sign a user in, publish content, and manage it.
> Source: official LinkedIn documentation on `learn.microsoft.com` only, read on **2026-12-15**.
> API version used here: **`202611`** (the latest listed on that date).
> All IDs, tokens and domains are placeholders.

> [!IMPORTANT]
> Read these five before designing anything. Details are in [section 7](#7-concerns-and-design-implications).
>
> 1. **Personal posting is self-serve. Company page posting is not.** It needs the vetted Community Management API, open only to registered legal organizations.
> 2. **Access tokens last 60 days**, and programmatic refresh tokens are only for approved partners.
> 3. **A `w_member_social` token is effectively write-only.** You cannot read back a member's posts, so you cannot check whether a timed-out publish succeeded.
> 4. **No idempotency key is documented** for post creation. A blind retry can publish twice.
> 5. **Every media file is pushed to LinkedIn as bytes.** None of these APIs accepts a media URL to pull from.

## Contents

1. [Official documentation used](#1-official-documentation-used)
2. [Credentials and authentication](#2-credentials-and-authentication)
3. [API summary](#3-api-summary)
4. [APIs](#4-apis)
5. [Input limits](#5-input-limits)
6. [Errors, rate limits, retries](#6-errors-rate-limits-retries)
7. [Concerns and design implications](#7-concerns-and-design-implications)
8. [Gaps and conflicts in the documentation](#8-gaps-and-conflicts-in-the-documentation)

---

## 1. Official documentation used

All pages read on **2026-12-15**. Base: `https://learn.microsoft.com/en-us/linkedin/`. Marketing pages were served in their default "November 2026" (`li-lms-2026-11`) view.

| Topic | Page |
|---|---|
| Getting access, open permissions | [shared/authentication/getting-access](https://learn.microsoft.com/en-us/linkedin/shared/authentication/getting-access) |
| OAuth overview | [shared/authentication/authentication](https://learn.microsoft.com/en-us/linkedin/shared/authentication/authentication) |
| 3-legged OAuth | [shared/authentication/authorization-code-flow](https://learn.microsoft.com/en-us/linkedin/shared/authentication/authorization-code-flow) |
| Refresh tokens | [shared/authentication/programmatic-refresh-tokens](https://learn.microsoft.com/en-us/linkedin/shared/authentication/programmatic-refresh-tokens) |
| Token introspection | [shared/authentication/token-introspection](https://learn.microsoft.com/en-us/linkedin/shared/authentication/token-introspection) |
| Developer portal tools | [shared/authentication/developer-portal-tools](https://learn.microsoft.com/en-us/linkedin/shared/authentication/developer-portal-tools) |
| Sign In with LinkedIn (OIDC) | [consumer/integrations/self-serve/sign-in-with-linkedin-v2](https://learn.microsoft.com/en-us/linkedin/consumer/integrations/self-serve/sign-in-with-linkedin-v2) |
| Share on LinkedIn | [consumer/integrations/self-serve/share-on-linkedin](https://learn.microsoft.com/en-us/linkedin/consumer/integrations/self-serve/share-on-linkedin) |
| Profile API, person ID | [shared/integrations/people/profile-api](https://learn.microsoft.com/en-us/linkedin/shared/integrations/people/profile-api) |
| URNs and IDs | [shared/api-guide/concepts/urns](https://learn.microsoft.com/en-us/linkedin/shared/api-guide/concepts/urns) |
| Rest.li protocol, URL encoding | [shared/api-guide/concepts/protocol-version](https://learn.microsoft.com/en-us/linkedin/shared/api-guide/concepts/protocol-version) |
| Errors | [shared/api-guide/concepts/error-handling](https://learn.microsoft.com/en-us/linkedin/shared/api-guide/concepts/error-handling) |
| Rate limits | [shared/api-guide/concepts/rate-limits](https://learn.microsoft.com/en-us/linkedin/shared/api-guide/concepts/rate-limits) |
| Secure applications | [shared/api-guide/best-practices/secure-applications](https://learn.microsoft.com/en-us/linkedin/shared/api-guide/best-practices/secure-applications) |
| Quick start (app, page, products) | [marketing/quick-start](https://learn.microsoft.com/en-us/linkedin/marketing/quick-start) |
| Access tiers and permissions | [marketing/increasing-access](https://learn.microsoft.com/en-us/linkedin/marketing/increasing-access) |
| Community Management overview | [marketing/community-management/community-management-overview](https://learn.microsoft.com/en-us/linkedin/marketing/community-management/community-management-overview) |
| Community Management app review | [marketing/community-management-app-review](https://learn.microsoft.com/en-us/linkedin/marketing/community-management-app-review) |
| Restricted uses | [marketing/restricted-use-cases](https://learn.microsoft.com/en-us/linkedin/marketing/restricted-use-cases) |
| Data storage requirements | [marketing/data-storage-requirements](https://learn.microsoft.com/en-us/linkedin/marketing/data-storage-requirements) |
| Versioning | [marketing/versioning](https://learn.microsoft.com/en-us/linkedin/marketing/versioning) |
| Migrations, sunset dates | [marketing/integrations/migrations](https://learn.microsoft.com/en-us/linkedin/marketing/integrations/migrations) |
| Marketing error responses | [marketing/error-responses](https://learn.microsoft.com/en-us/linkedin/marketing/error-responses) |
| Posts API | [marketing/community-management/shares/posts-api](https://learn.microsoft.com/en-us/linkedin/marketing/community-management/shares/posts-api) |
| Post schema | [.../shares/post-api-schema](https://learn.microsoft.com/en-us/linkedin/marketing/community-management/shares/post-api-schema) |
| `little` text format | [.../shares/little-text-format](https://learn.microsoft.com/en-us/linkedin/marketing/community-management/shares/little-text-format) |
| Images API | [.../shares/images-api](https://learn.microsoft.com/en-us/linkedin/marketing/community-management/shares/images-api) |
| Videos API | [.../shares/videos-api](https://learn.microsoft.com/en-us/linkedin/marketing/community-management/shares/videos-api) |
| Documents API | [.../shares/documents-api](https://learn.microsoft.com/en-us/linkedin/marketing/community-management/shares/documents-api) |
| MultiImage API | [.../shares/multiimage-post-api](https://learn.microsoft.com/en-us/linkedin/marketing/community-management/shares/multiimage-post-api) |
| Poll API | [.../shares/poll-post-api](https://learn.microsoft.com/en-us/linkedin/marketing/community-management/shares/poll-post-api) |
| Article content | [marketing/integrations/ads/advertising-targeting/version/article-ads-integrations](https://learn.microsoft.com/en-us/linkedin/marketing/integrations/ads/advertising-targeting/version/article-ads-integrations) |
| Assets API (image byte upload rules) | [.../shares/vector-asset-api](https://learn.microsoft.com/en-us/linkedin/marketing/community-management/shares/vector-asset-api) |
| Comments API | [.../shares/comments-api](https://learn.microsoft.com/en-us/linkedin/marketing/community-management/shares/comments-api) |
| Reactions API | [.../shares/reactions-api](https://learn.microsoft.com/en-us/linkedin/marketing/community-management/shares/reactions-api) |
| Organization access control | [marketing/community-management/organizations/organization-access-control-by-role](https://learn.microsoft.com/en-us/linkedin/marketing/community-management/organizations/organization-access-control-by-role) |
| Organization lookup | [.../organizations/organization-lookup-api](https://learn.microsoft.com/en-us/linkedin/marketing/community-management/organizations/organization-lookup-api) |

Not opened (outside `learn.microsoft.com`): the LinkedIn Help article on [associating an app with a Page](https://www.linkedin.com/help/linkedin/answer/a548360), the API Terms of Use, and the Developer Portal screens (they need a login).

---

## 2. Credentials and authentication

### 2.1 Which products to request

| Product (Developer Portal, **Products** tab) | Scopes you get | Approval | Use it for |
|---|---|---|---|
| Sign In with LinkedIn using OpenID Connect | `openid`, `profile`, `email` | Self-serve | Who the user is |
| Share on LinkedIn | `w_member_social` | Self-serve | Posting to the user's **personal** profile |
| Community Management API, Development tier | `w_organization_social`, `r_organization_social`, `rw_organization_admin`, `w_member_social`, `w_member_social_feed`, `w_organization_social_feed`, `r_organization_social_feed`, `r_basicprofile`, others | **Vetted** | Posting to a **company page** (testing) |
| Community Management API, Standard tier | same | **Vetted again** (screencast, test credentials) | Company pages in production |

> [!WARNING]
> Community Management requirements:
> - Registered legal organizations, commercial use only.
> - Verified business email (personal email addresses fail vetting), legal name, registered address, website, privacy policy.
> - A super admin of your LinkedIn Page must have verified the app.
> - The request is only available on a **new app that has no other API products**. So plan for **two apps** (two client ID/secret pairs): one for personal posting, one for company pages.
> - A rejected app cannot re-apply. Create a new app.
> - Development tier: build and finish integration within 12 months; 500 calls per app and 100 per member per 24 h; no `BATCH_GET`.

`r_member_social` (read a member's own posts) is **closed**: LinkedIn is not accepting requests.

### 2.2 Create the app (numbered steps)

1. Create a **LinkedIn Page** for your organization (or use an existing one).
2. Open `https://www.linkedin.com/developers/apps/new` and create a developer application associated with that Page. The exact form fields are not listed in the documentation.
3. Have a Page super admin **verify** the app-to-Page association (required for Community Management review).
4. **Auth** tab: copy the **Client ID** and **Primary Client Secret**. Keep the secret server-side only.
5. **Auth** tab: add the redirect URL, exactly:
   `https://your-domain.example/social-publisher/callback/linkedin`
   It must be absolute HTTPS, with no `#`. Query parameters are ignored.
6. **Products** tab: add the products from the table above.
7. **Auth** tab: confirm the scopes now listed. Only listed scopes can be requested.
8. For company pages: submit the Community Management access form on the separate app, then later the Standard tier form.
9. Secret rotation: **Auth** tab, "Generate a New Client Secret". The old one stays valid as the secondary secret until you delete it.

### 2.3 Authentication flow

```mermaid
sequenceDiagram
    autonumber
    participant U as User browser
    participant S as social-publisher
    participant L as www.linkedin.com
    participant A as api.linkedin.com
    U->>S: Connect LinkedIn
    S->>S: Create and store random state
    S-->>U: Redirect to /oauth/v2/authorization
    U->>L: Log in and consent
    L-->>U: Redirect to callback with code and state
    U->>S: GET callback
    S->>S: Compare state
    S->>L: POST /oauth/v2/accessToken
    L-->>S: access_token, expires_in (refresh token only for partners)
    S->>A: GET /v2/userinfo
    A-->>S: sub, name
    S->>S: Encrypt and store tokens and expiry
    Note over S,L: About 60 days later, send the user through step 3 again
```

### 2.4 Set these first

Run every block in this file in **bash** (macOS or Linux), in one terminal session, with `curl`, `jq` and `openssl` installed. Replace the placeholder values. Never commit real values.

```bash
export CLIENT_ID="replace-with-client-id"
export CLIENT_SECRET="replace-with-client-secret"
export REDIRECT_URI="https://your-domain.example/social-publisher/callback/linkedin"
export LI_VERSION="202611"
export SCOPES="openid profile w_member_social"

export ACCESS_TOKEN="filled-by-section-4.2"
export REFRESH_TOKEN="filled-by-section-4.2-if-returned"
export PERSON_ID="filled-by-section-4.6"
export ORG_ID="replace-with-organization-numeric-id"
export AUTHOR="urn:li:person:$PERSON_ID"

export IMAGE_FILE="$HOME/sample.jpg"
export IMAGE_FILE_2="$HOME/sample2.jpg"
export VIDEO_FILE="$HOME/sample.mp4"
export THUMB_FILE=""
export CAPTIONS_FILE=""
export DOC_FILE="$HOME/sample.pdf"

export WORK="$(mktemp -d)"

urlencode() { jq -rn --arg v "$1" '$v|@uri'; }

header() { grep -i "^$1:" "$2" | tail -n 1 | sed 's/^[^:]*:[[:space:]]*//' | tr -d '\r'; }

little_escape() { printf '%s' "$1" | sed 's/[][\\|{}@()<>*_~]/\\&/g'; }

base_post() {
  jq -n --arg author "$AUTHOR" --arg text "$(little_escape "$1")" '{
    author: $author,
    commentary: $text,
    visibility: "PUBLIC",
    distribution: {feedDistribution: "MAIN_FEED", targetEntities: [], thirdPartyDistributionChannels: []},
    lifecycleState: "PUBLISHED",
    isReshareDisabledByAuthor: false
  }'
}

create_post() {
  curl -sS -D "$WORK/post.h" -o "$WORK/post.json" -w 'HTTP %{http_code}\n' \
    -X POST "https://api.linkedin.com/rest/posts" \
    -H "Authorization: Bearer $ACCESS_TOKEN" \
    -H "Linkedin-Version: $LI_VERSION" \
    -H "X-Restli-Protocol-Version: 2.0.0" \
    -H "Content-Type: application/json" \
    --data "$1"
  export POST_URN="$(header x-restli-id "$WORK/post.h")"
  echo "POST_URN=$POST_URN"
  cat "$WORK/post.json"
}
```

> [!NOTE]
> To post as a company page, use the Community Management app's token and set `export AUTHOR="urn:li:organization:$ORG_ID"` (and use it as the media `owner`).

### 2.5 Versioning and standard headers

**REST headers**, used by every `https://api.linkedin.com/rest/...` call:

| Header | Value |
|---|---|
| `Authorization` | `Bearer <access token>` |
| `Linkedin-Version` | `YYYYMM`, here `202611` |
| `X-Restli-Protocol-Version` | `2.0.0` |
| `Content-Type` | `application/json` (when there is a JSON body) |

- A new version is published monthly and supported for at least one year. No version is applied by default.
- Missing header: `400 VERSION_MISSING`. Sunset version: `426 NONEXISTENT_VERSION`.

| Version | Sunset |
|---|---|
| 202511 and older | already sunset |
| **202601** | **2027-01-15** (one month after this file was written) |
| 202602 | 2027-02-15 |
| 202606 | 2027-06-15 |
| **202611** | 2027-11-16 |

`/oauth/v2/*` and `/v2/userinfo` are documented without the version header.

URNs placed in a URL path or query must be **percent-encoded** (`urn:li:share:1` becomes `urn%3Ali%3Ashare%3A1`). Inside `List(...)`, encode the values but not the separating commas or the parentheses.

---

## 3. API summary

| # | Method | API (URL) | What it does | Scope / product |
|---|---|---|---|---|
| 4.1 | GET | `https://www.linkedin.com/oauth/v2/authorization` | Consent screen | requested scopes |
| 4.2 | POST | `https://www.linkedin.com/oauth/v2/accessToken` | Code to token | client credentials |
| 4.3 | POST | `https://www.linkedin.com/oauth/v2/accessToken` | Refresh token | partners only |
| 4.4 | POST | `https://www.linkedin.com/oauth/v2/introspectToken` | Token status | client credentials |
| 4.5 | n/a | Revoke | **No documented endpoint** | n/a |
| 4.6 | GET | `https://api.linkedin.com/v2/userinfo` | Signed-in member | `openid profile` (OIDC) |
| 4.7 | GET | `/rest/organizationAcls?q=roleAssignee` | Pages the member can manage | `rw_organization_admin` (CM) |
| 4.8 | GET | `/rest/organizations/{id}` | Page name, logo | `rw_organization_admin` (CM) |
| 4.9 | POST | `/rest/images?action=initializeUpload` | Register image | `w_member_social` / `w_organization_social` |
| 4.10 | PUT | returned `uploadUrl` | Send image bytes | token required |
| 4.11 | GET | `/rest/images/{imageUrn}` | Image status | not `w_member_social` alone |
| 4.12 | POST | `/rest/videos?action=initializeUpload` | Register video | `w_member_social` / `w_organization_social` |
| 4.13 | PUT | returned part URLs | Send video parts | no token |
| 4.14 | POST | returned `captionsUploadUrl` | SRT captions | signed URL |
| 4.15 | PUT | returned `thumbnailUploadUrl` | Thumbnail | signed URL |
| 4.16 | POST | `/rest/videos?action=finalizeUpload` | Join parts | same as 4.12 |
| 4.17 | GET | `/rest/videos/{videoUrn}` | Video status | see note |
| 4.18 | POST | `/rest/documents?action=initializeUpload` | Register document | `w_member_social` / `w_organization_social` |
| 4.19 | PUT | returned `uploadUrl` | Send document bytes | token shown in sample |
| 4.20 | GET | `/rest/documents/{documentUrn}` | Document status | see note |
| 4.21 to 4.28 | POST | `/rest/posts` | Text, image, multi-image, video, document, article, poll, reshare | `w_member_social` / `w_organization_social` |
| 4.29 | GET | `/rest/posts/{postUrn}` | Read a post | `r_organization_social` (member: `r_member_social`, closed) |
| 4.30 | GET | `/rest/posts?ids=List(...)` | Batch read | same; not in Development tier |
| 4.31 | GET | `/rest/posts?q=author` | List posts of an author | same as 4.29 |
| 4.32 | POST | `/rest/posts/{postUrn}` | Partial update | write scope |
| 4.33 | DELETE | `/rest/posts/{postUrn}` | Delete | write scope |
| 4.34 | POST, DELETE | `/rest/socialActions/{urn}/comments` | Comment | `w_*_social_feed` (CM) |
| 4.35 | POST, DELETE | `/rest/reactions` | Like and other reactions | `w_*_social_feed` (CM) |

`/rest/...` means `https://api.linkedin.com/rest/...`. "CM" means the Community Management product.

---

## 4. APIs

### Sign-in and accounts

### 4.1 Authorization URL

| Item | Detail |
|---|---|
| Method | GET (browser redirect) |
| URL | `https://www.linkedin.com/oauth/v2/authorization` |
| Headers | none |
| Query params | `response_type=code` (required), `client_id` (required), `redirect_uri` (required, must match a registered URL), `scope` (required, space-delimited, URL-encoded), `state` (optional in the parameter table, treat as required for CSRF). `enable_extended_login=true` enables Google/Apple/passkey login on platforms other than desktop and Android web |
| Request | none |
| Response | Redirect to `redirect_uri` with `code` and `state`, or with `error`, `error_description`, `state` |
| What it does | Asks the member to grant all requested scopes (all or nothing) |
| Doc link | [authorization-code-flow](https://learn.microsoft.com/en-us/linkedin/shared/authentication/authorization-code-flow) |

```json
{ "success": { "code": "<AUTH_CODE>", "state": "<YOUR_STATE>" },
  "failure": { "error": "user_cancelled_authorize", "error_description": "<text>", "state": "<YOUR_STATE>" } }
```

`error` is `user_cancelled_login` or `user_cancelled_authorize`. The code lives **30 minutes**. If the member already consented, is logged in and the token has not expired, the consent screen is skipped.

```bash
export STATE="$(openssl rand -hex 16)"
echo "https://www.linkedin.com/oauth/v2/authorization?response_type=code&client_id=$(urlencode "$CLIENT_ID")&redirect_uri=$(urlencode "$REDIRECT_URI")&state=$STATE&scope=$(urlencode "$SCOPES")"
```

Open the printed URL, approve, then copy `code` from the address bar (check that `state` matches):

```bash
export AUTH_CODE="replace-with-code-from-redirect"
```

> [!CAUTION]
> Requesting a different scope set than previously granted **invalidates all of that member's previous access tokens** for the app.

### 4.2 Exchange the code for tokens

| Item | Detail |
|---|---|
| Method | POST |
| URL | `https://www.linkedin.com/oauth/v2/accessToken` |
| Headers | `Content-Type: application/x-www-form-urlencoded` |
| Query params | none |
| Request | form fields `grant_type=authorization_code`, `code`, `client_id`, `client_secret`, `redirect_uri` (all required) |
| Response | `access_token`, `expires_in`, `scope`; `refresh_token` and `refresh_token_expires_in` only if the app has programmatic refresh |
| What it does | Issues the member access token |
| Doc link | [authorization-code-flow](https://learn.microsoft.com/en-us/linkedin/shared/authentication/authorization-code-flow) |

```json
{ "grant_type": "authorization_code", "code": "<AUTH_CODE>", "client_id": "<CLIENT_ID>",
  "client_secret": "<CLIENT_SECRET>", "redirect_uri": "https://your-domain.example/social-publisher/callback/linkedin" }
```

(Shown as JSON for readability. Send it form-encoded.)

```json
{
  "access_token": "<ACCESS_TOKEN>",
  "expires_in": 5184000,
  "scope": "<granted scopes>"
}
```

`5184000` seconds is 60 days. Plan for tokens of **at least 1000 characters**.

```bash
curl -sS -X POST "https://www.linkedin.com/oauth/v2/accessToken" \
  --data-urlencode "grant_type=authorization_code" \
  --data-urlencode "code=$AUTH_CODE" \
  --data-urlencode "client_id=$CLIENT_ID" \
  --data-urlencode "client_secret=$CLIENT_SECRET" \
  --data-urlencode "redirect_uri=$REDIRECT_URI" \
  -o "$WORK/token.json" -w 'HTTP %{http_code}\n'
export ACCESS_TOKEN="$(jq -r '.access_token // empty' "$WORK/token.json")"
export REFRESH_TOKEN="$(jq -r '.refresh_token // empty' "$WORK/token.json")"
jq '{expires_in, scope, refresh_token_expires_in, error, error_description}' "$WORK/token.json"
```

### 4.3 Refresh the access token (approved partners only)

| Item | Detail |
|---|---|
| Method | POST |
| URL | `https://www.linkedin.com/oauth/v2/accessToken` |
| Headers | `Content-Type: application/x-www-form-urlencoded` |
| Query params | none |
| Request | `grant_type=refresh_token`, `refresh_token`, `client_id`, `client_secret` |
| Response | `access_token`, `expires_in`, `refresh_token`, `refresh_token_expires_in`, `scope` |
| What it does | New 60-day access token. The refresh token's 365-day life is **not** extended |
| Doc link | [programmatic-refresh-tokens](https://learn.microsoft.com/en-us/linkedin/shared/authentication/programmatic-refresh-tokens) |

**Eligibility:** approved Marketing Developer Platform partners only. A self-serve app should assume it gets no refresh token.

```json
{ "grant_type": "refresh_token", "refresh_token": "<REFRESH_TOKEN>", "client_id": "<CLIENT_ID>", "client_secret": "<CLIENT_SECRET>" }
```

```json
{ "access_token": "<NEW_ACCESS_TOKEN>", "expires_in": 5184000, "refresh_token": "<REFRESH_TOKEN>",
  "refresh_token_expires_in": 26438400, "scope": "<granted scopes>" }
```

The numbers above are illustrative (59 days into a 365-day refresh token leaves 306 days).

```bash
curl -sS -X POST "https://www.linkedin.com/oauth/v2/accessToken" \
  --data-urlencode "grant_type=refresh_token" \
  --data-urlencode "refresh_token=$REFRESH_TOKEN" \
  --data-urlencode "client_id=$CLIENT_ID" \
  --data-urlencode "client_secret=$CLIENT_SECRET"
```

Failure: `400 invalid_request` "The provided authorization grant or refresh token is invalid, expired or revoked". Send the user through 4.1 again. Refresh usage also has a daily per-app quota, visible in the portal.

### 4.4 Token introspection

| Item | Detail |
|---|---|
| Method | POST |
| URL | `https://www.linkedin.com/oauth/v2/introspectToken` |
| Headers | `Content-Type: application/x-www-form-urlencoded` |
| Query params | none |
| Request | `client_id`, `client_secret`, `token` (all required) |
| Response | `active` (required), and optionally `status` (`active`, `expired`, `revoked`), `scope`, `client_id`, `created_at`, `authorized_at`, `expires_at` (epoch **seconds**), `auth_type` (`2L`, `3L`, `Enterprise_User`) |
| What it does | Checks a token without calling a member API |
| Doc link | [token-introspection](https://learn.microsoft.com/en-us/linkedin/shared/authentication/token-introspection) |

```json
{ "client_id": "<CLIENT_ID>", "client_secret": "<CLIENT_SECRET>", "token": "<ACCESS_TOKEN>" }
```

```json
{ "active": true, "status": "active", "client_id": "<CLIENT_ID>", "auth_type": "3L",
  "authorized_at": 1765000000, "created_at": 1765000000, "expires_at": 1770184000,
  "scope": "openid,profile,w_member_social" }
```

Status codes: `200`, `400` (bad client ID or token), `401` (bad secret). A token from another app returns `200` with `active: false`.

```bash
curl -sS -X POST "https://www.linkedin.com/oauth/v2/introspectToken" \
  --data-urlencode "client_id=$CLIENT_ID" \
  --data-urlencode "client_secret=$CLIENT_SECRET" \
  --data-urlencode "token=$ACCESS_TOKEN" | jq .
```

### 4.5 Revoke

| Item | Detail |
|---|---|
| Method | not documented |
| URL | not documented |
| Headers | n/a |
| Query params | n/a |
| Request | n/a |
| Response | n/a |
| What it does | A member can remove your app in their LinkedIn privacy settings; calls then fail with `401` |
| Doc link | [error-handling](https://learn.microsoft.com/en-us/linkedin/shared/api-guide/concepts/error-handling) |

> [!WARNING]
> **No token revocation endpoint was found in LinkedIn's documentation on learn.microsoft.com.** Third-party sites mention one, but it is not reproduced here. On "disconnect", delete your stored tokens and tell the user to remove the app in LinkedIn settings. There is therefore no JSON or curl for this section.

### 4.6 Userinfo (signed-in member)

| Item | Detail |
|---|---|
| Method | GET |
| URL | `https://api.linkedin.com/v2/userinfo` |
| Headers | `Authorization: Bearer <token>` |
| Query params | none |
| Request | none |
| Response | `sub`, `name`, `given_name`, `family_name`, `picture`, `locale`, optional `email`, `email_verified` |
| What it does | Identifies the member; `sub` is used to build `urn:li:person:{sub}` |
| Doc link | [sign-in-with-linkedin-v2](https://learn.microsoft.com/en-us/linkedin/consumer/integrations/self-serve/sign-in-with-linkedin-v2) |

```json
{ "sub": "<PERSON_ID>", "name": "<Full Name>", "given_name": "<First>", "family_name": "<Last>",
  "picture": "<https url>", "locale": "en-US", "email": "<optional>", "email_verified": true }
```

`email` and `email_verified` need the `email` scope and may still be absent. OIDC here does not verify identity. The person ID is **unique per application**: never share it between apps.

```bash
curl -sS "https://api.linkedin.com/v2/userinfo" -H "Authorization: Bearer $ACCESS_TOKEN" -o "$WORK/me.json" -w 'HTTP %{http_code}\n'
export PERSON_ID="$(jq -r '.sub // empty' "$WORK/me.json")"
export AUTHOR="urn:li:person:$PERSON_ID"
jq . "$WORK/me.json"
```

The token response can also carry an OIDC ID token (JWT, RS256). Keys: `https://www.linkedin.com/oauth/openid/jwks`; discovery: `https://www.linkedin.com/oauth/.well-known/openid-configuration`; `iss` is `https://www.linkedin.com`.

### 4.7 Organizations the member can administer

| Item | Detail |
|---|---|
| Method | GET |
| URL | `https://api.linkedin.com/rest/organizationAcls` |
| Headers | REST headers |
| Query params | `q=roleAssignee` (required); `role`, `state` (optional); `start`, `count` |
| Request | none |
| Response | `elements[]` of `role`, `state`, organization URN, `roleAssignee`; `paging` |
| What it does | Lists the member's Page roles |
| Doc link | [organization-access-control-by-role](https://learn.microsoft.com/en-us/linkedin/marketing/community-management/organizations/organization-access-control-by-role) |

Scope: `rw_organization_admin` in Community Management (the page also lists `r_organization_admin`, which belongs to Advertising).

```json
{
  "elements": [
    { "role": "ADMINISTRATOR", "state": "APPROVED",
      "organization": "urn:li:organization:<ORG_ID>", "roleAssignee": "urn:li:person:<PERSON_ID>" }
  ],
  "paging": { "start": 0, "count": 10, "links": [] }
}
```

> [!CAUTION]
> Some samples on the same page name the field `organizationTarget` instead of `organization`. Parse both.

Roles that may post: `ADMINISTRATOR`, `DIRECT_SPONSORED_CONTENT_POSTER`, and the content admin role, written `CONTENT_ADMINISTRATOR` on this page and `CONTENT_ADMIN` on the Posts page. Accept both. `DIRECT_SPONSORED_CONTENT_POSTER` is described as for sponsored (ad) content. Roles cannot be granted through the API. States: `APPROVED`, `REJECTED`, `REQUESTED`, `REVOKED`.

```bash
curl -sS "https://api.linkedin.com/rest/organizationAcls?q=roleAssignee&state=APPROVED&count=100&start=0" \
  -H "Authorization: Bearer $ACCESS_TOKEN" \
  -H "Linkedin-Version: $LI_VERSION" \
  -H "X-Restli-Protocol-Version: 2.0.0" -o "$WORK/acls.json" -w 'HTTP %{http_code}\n'
jq '.elements[]? | {org: (.organization // .organizationTarget), role, state}' "$WORK/acls.json"
export ORG_ID="$(jq -r '[.elements[]? | (.organization // .organizationTarget)][0] // empty | split(":") | last' "$WORK/acls.json")"
```

### 4.8 Organization details

| Item | Detail |
|---|---|
| Method | GET |
| URL | `https://api.linkedin.com/rest/organizations/{organizationId}` (numeric ID, not URN) |
| Headers | REST headers |
| Query params | none |
| Request | none |
| Response | `id`, `localizedName`, `vanityName`, `logoV2`, and more for administrators |
| What it does | Display name and logo for an account picker |
| Doc link | [organization-lookup-api](https://learn.microsoft.com/en-us/linkedin/marketing/community-management/organizations/organization-lookup-api) |

```json
{ "id": 1234567, "localizedName": "<Page name>", "vanityName": "<vanity>",
  "logoV2": { "original": "urn:li:digitalmediaAsset:<ID>", "cropped": "urn:li:digitalmediaAsset:<ID>" } }
```

Non-administrators get `403`; use `/rest/organizationsLookup?ids=List(id1,id2)` for limited public fields.

```bash
curl -sS "https://api.linkedin.com/rest/organizations/$ORG_ID" \
  -H "Authorization: Bearer $ACCESS_TOKEN" \
  -H "Linkedin-Version: $LI_VERSION" \
  -H "X-Restli-Protocol-Version: 2.0.0" | jq '{id, localizedName, vanityName}'
```

### Images

Flow: initialize (4.9), PUT bytes (4.10), then reference `urn:li:image:...` in a post.

### 4.9 Initialize image upload

| Item | Detail |
|---|---|
| Method | POST |
| URL | `https://api.linkedin.com/rest/images` |
| Headers | REST headers |
| Query params | `action=initializeUpload` |
| Request | `initializeUploadRequest.owner` (required: person or organization URN); `initializeUploadRequest.mediaLibraryMetadata` (optional, ad accounts) |
| Response | `value.uploadUrl`, `value.uploadUrlExpiresAt` (ms), `value.image` |
| What it does | Reserves an image URN and an upload URL |
| Doc link | [images-api](https://learn.microsoft.com/en-us/linkedin/marketing/community-management/shares/images-api) |

```json
{ "initializeUploadRequest": { "owner": "urn:li:person:<PERSON_ID>" } }
```

```json
{ "value": { "uploadUrlExpiresAt": 1765000000000, "uploadUrl": "https://www.linkedin.com/dms-uploads/<...>",
             "image": "urn:li:image:<IMAGE_ID>" } }
```

```bash
curl -sS -X POST "https://api.linkedin.com/rest/images?action=initializeUpload" \
  -H "Authorization: Bearer $ACCESS_TOKEN" \
  -H "Linkedin-Version: $LI_VERSION" \
  -H "X-Restli-Protocol-Version: 2.0.0" \
  -H "Content-Type: application/json" \
  --data "$(jq -n --arg o "$AUTHOR" '{initializeUploadRequest:{owner:$o}}')" \
  -o "$WORK/img.json" -w 'HTTP %{http_code}\n'
export IMAGE_UPLOAD_URL="$(jq -r '.value.uploadUrl' "$WORK/img.json")"
export IMAGE_URN="$(jq -r '.value.image' "$WORK/img.json")"
echo "$IMAGE_URN"
```

### 4.10 Upload image bytes

| Item | Detail |
|---|---|
| Method | PUT |
| URL | `value.uploadUrl` from 4.9 (use as returned) |
| Headers | `Authorization: Bearer <token>` (required for images) |
| Query params | already in the URL |
| Request | raw file bytes |
| Response | `201` with empty body (documented sample) |
| What it does | Stores the image |
| Doc link | [vector-asset-api, Upload the Image](https://learn.microsoft.com/en-us/linkedin/marketing/community-management/shares/vector-asset-api) (the Images page points here) |

```json
{ "request": "binary JPG, PNG or GIF bytes, not JSON" }
```

```json
{ "status": 201, "body": "" }
```

```bash
curl -sS -X PUT "$IMAGE_UPLOAD_URL" \
  -H "Authorization: Bearer $ACCESS_TOKEN" \
  --upload-file "$IMAGE_FILE" -o /dev/null -w 'HTTP %{http_code}\n'
```

### 4.11 Get image (status)

| Item | Detail |
|---|---|
| Method | GET |
| URL | `https://api.linkedin.com/rest/images/{imageUrn}` (batch: `?ids=List(urn1,urn2)`) |
| Headers | REST headers |
| Query params | none for a single image |
| Request | none |
| Response | `id`, `owner`, `status`, `downloadUrl`, `downloadUrlExpiresAt` |
| What it does | Reports processing status |
| Doc link | [images-api](https://learn.microsoft.com/en-us/linkedin/marketing/community-management/shares/images-api) |

```json
{ "id": "urn:li:image:<IMAGE_ID>", "owner": "urn:li:organization:<ORG_ID>", "status": "AVAILABLE",
  "downloadUrl": "https://media.licdn.com/<...>", "downloadUrlExpiresAt": 1765000000000 }
```

`status`: `WAITING_UPLOAD`, `PROCESSING`, `AVAILABLE`, `PROCESSING_FAILED`.

> [!WARNING]
> Documented: a token that only has `w_member_social` **cannot GET** `/rest/images`. Expect `403` for personal-profile integrations.

```bash
curl -sS "https://api.linkedin.com/rest/images/$(urlencode "$IMAGE_URN")" \
  -H "Authorization: Bearer $ACCESS_TOKEN" \
  -H "Linkedin-Version: $LI_VERSION" \
  -H "X-Restli-Protocol-Version: 2.0.0" | jq .
```

### Video

Flow: initialize (4.12), PUT each part and keep its ETag (4.13), optional captions (4.14) and thumbnail (4.15), finalize (4.16), poll until `AVAILABLE` (4.17), create the post (4.24).

```mermaid
sequenceDiagram
    participant S as social-publisher
    participant R as api.linkedin.com/rest
    participant D as LinkedIn upload host
    S->>R: initializeUpload (owner, fileSizeBytes)
    R-->>S: video URN, uploadToken, part URLs
    loop each part, byte range from instructions
        S->>D: PUT bytes
        D-->>S: ETag
    end
    opt captions or thumbnail
        S->>D: upload to the returned URLs
    end
    S->>R: finalizeUpload (ETags in order)
    loop until AVAILABLE or PROCESSING_FAILED
        S->>R: GET video
    end
    S->>R: POST /posts
    R-->>S: x-restli-id
```

### 4.12 Initialize video upload

| Item | Detail |
|---|---|
| Method | POST |
| URL | `https://api.linkedin.com/rest/videos` |
| Headers | REST headers |
| Query params | `action=initializeUpload` |
| Request | `owner` (required), `fileSizeBytes` (required), `uploadCaptions`, `uploadThumbnail` (default false), optional `mediaLibraryMetadata`, `templateName`, `linkbackContext` (202602+) |
| Response | `value.video`, `value.uploadToken`, `value.uploadUrlsExpireAt`, `value.uploadInstructions[]` (`firstByte`, `lastByte`, `uploadUrl`), `captionsUploadUrl`, `thumbnailUploadUrl` when requested |
| What it does | Reserves a video URN and returns the part plan |
| Doc link | [videos-api](https://learn.microsoft.com/en-us/linkedin/marketing/community-management/shares/videos-api) |

```json
{ "initializeUploadRequest": { "owner": "urn:li:person:<PERSON_ID>", "fileSizeBytes": 10485760,
                               "uploadCaptions": false, "uploadThumbnail": false } }
```

```json
{
  "value": {
    "video": "urn:li:video:<VIDEO_ID>",
    "uploadToken": "",
    "uploadUrlsExpireAt": 1765000000000,
    "uploadInstructions": [
      { "firstByte": 0, "lastByte": 4194303, "uploadUrl": "https://www.linkedin.com/dms-uploads/<part1>" },
      { "firstByte": 4194304, "lastByte": 8388607, "uploadUrl": "https://www.linkedin.com/dms-uploads/<part2>" },
      { "firstByte": 8388608, "lastByte": 10485759, "uploadUrl": "https://www.linkedin.com/dms-uploads/<part3>" }
    ]
  }
}
```

`uploadToken` may be an empty string; send it back unchanged.

```bash
export VIDEO_SIZE="$(wc -c < "$VIDEO_FILE" | tr -d ' ')"
WANT_CAPTIONS=false; if [ -n "$CAPTIONS_FILE" ]; then WANT_CAPTIONS=true; fi
WANT_THUMB=false; if [ -n "$THUMB_FILE" ]; then WANT_THUMB=true; fi
curl -sS -X POST "https://api.linkedin.com/rest/videos?action=initializeUpload" \
  -H "Authorization: Bearer $ACCESS_TOKEN" \
  -H "Linkedin-Version: $LI_VERSION" \
  -H "X-Restli-Protocol-Version: 2.0.0" \
  -H "Content-Type: application/json" \
  --data "$(jq -n --arg o "$AUTHOR" --argjson s "$VIDEO_SIZE" --argjson c "$WANT_CAPTIONS" --argjson t "$WANT_THUMB" \
      '{initializeUploadRequest:{owner:$o, fileSizeBytes:$s, uploadCaptions:$c, uploadThumbnail:$t}}')" \
  -o "$WORK/video.json" -w 'HTTP %{http_code}\n'
export VIDEO_URN="$(jq -r '.value.video' "$WORK/video.json")"
export UPLOAD_TOKEN="$(jq -r '.value.uploadToken // ""' "$WORK/video.json")"
echo "$VIDEO_URN parts=$(jq '.value.uploadInstructions | length' "$WORK/video.json")"
```

### 4.13 Upload video parts

| Item | Detail |
|---|---|
| Method | PUT, one per instruction |
| URL | `uploadInstructions[i].uploadUrl` |
| Headers | `Content-Type: application/octet-stream`. **Do not send `Authorization`** |
| Query params | already in the URL |
| Request | bytes `firstByte` to `lastByte`, inclusive |
| Response | `200` with an `etag` header |
| What it does | Stores one part |
| Doc link | [videos-api](https://learn.microsoft.com/en-us/linkedin/marketing/community-management/shares/videos-api), token rule from [vector-asset-api](https://learn.microsoft.com/en-us/linkedin/marketing/community-management/shares/vector-asset-api) |

```json
{ "request": "binary bytes of one range, not JSON" }
```

```json
{ "status": 200, "headers": { "etag": "<PART_ID>" }, "body": "" }
```

> [!TIP]
> Cut parts using the returned byte ranges, never a fixed size. The page's prose says `split -b 4194303`, its own sample range is 4,194,304 bytes.

```bash
PARTS="$(jq '.value.uploadInstructions | length' "$WORK/video.json")"
: > "$WORK/etags.txt"
i=0
while [ "$i" -lt "$PARTS" ]; do
  FIRST="$(jq -r ".value.uploadInstructions[$i].firstByte" "$WORK/video.json")"
  LAST="$(jq -r ".value.uploadInstructions[$i].lastByte" "$WORK/video.json")"
  URL="$(jq -r ".value.uploadInstructions[$i].uploadUrl" "$WORK/video.json")"
  tail -c +"$((FIRST + 1))" "$VIDEO_FILE" | head -c "$((LAST - FIRST + 1))" > "$WORK/part.bin"
  CODE="$(curl -sS -X PUT "$URL" -H "Content-Type: application/octet-stream" \
      --data-binary @"$WORK/part.bin" -D "$WORK/part.h" -o /dev/null -w '%{http_code}')"
  ETAG="$(header etag "$WORK/part.h" | tr -d '"')"
  echo "part $((i + 1))/$PARTS HTTP $CODE"
  if [ "$CODE" != "200" ] || [ -z "$ETAG" ]; then echo "upload failed, stop here"; break; fi
  printf '%s\n' "$ETAG" >> "$WORK/etags.txt"
  i=$((i + 1))
done
```

### 4.14 Upload captions (optional)

| Item | Detail |
|---|---|
| Method | POST |
| URL | `value.captionsUploadUrl` |
| Headers | `Content-Type: multipart/form-data` (curl sets it with the boundary) |
| Query params | already in the URL |
| Request | form field `metadata` (JSON) and file field `file` (SRT, `text/plain`) |
| Response | `201` |
| What it does | Attaches one caption file (English only) |
| Doc link | [videos-api](https://learn.microsoft.com/en-us/linkedin/marketing/community-management/shares/videos-api) |

```json
{ "format": "SRT", "formattedForEasyReader": true, "largeText": true, "source": "USER_PROVIDED",
  "locale": { "variant": "AMERICAN", "country": "US", "language": "EN" }, "transcriptType": "CLOSED_CAPTION" }
```

```json
{ "status": 201 }
```

The values above are the documented sample; the full list of allowed values is not documented.

```bash
if [ -n "$CAPTIONS_FILE" ]; then
  curl -sS -X POST "$(jq -r '.value.captionsUploadUrl' "$WORK/video.json")" \
    --form-string 'metadata={"format":"SRT","formattedForEasyReader":true,"largeText":true,"source":"USER_PROVIDED","locale":{"variant":"AMERICAN","country":"US","language":"EN"},"transcriptType":"CLOSED_CAPTION"}' \
    -F "file=@$CAPTIONS_FILE;type=text/plain" -o /dev/null -w 'HTTP %{http_code}\n'
fi
```

### 4.15 Upload thumbnail (optional)

| Item | Detail |
|---|---|
| Method | PUT |
| URL | `value.thumbnailUploadUrl` |
| Headers | `media-type-family: STILLIMAGE`, `Content-Type: application/octet-stream` |
| Query params | already in the URL |
| Request | image bytes |
| Response | `201` |
| What it does | Custom thumbnail. Without it LinkedIn may generate one |
| Doc link | [videos-api](https://learn.microsoft.com/en-us/linkedin/marketing/community-management/shares/videos-api) |

```json
{ "request": "binary image bytes, not JSON" }
```

```json
{ "status": 201 }
```

Thumbnail size, dimensions and formats are not documented (the sample uses JPG).

```bash
if [ -n "$THUMB_FILE" ]; then
  curl -sS -X PUT "$(jq -r '.value.thumbnailUploadUrl' "$WORK/video.json")" \
    -H "media-type-family: STILLIMAGE" \
    -H "Content-Type: application/octet-stream" \
    --upload-file "$THUMB_FILE" -o /dev/null -w 'HTTP %{http_code}\n'
fi
```

### 4.16 Finalize video upload

| Item | Detail |
|---|---|
| Method | POST |
| URL | `https://api.linkedin.com/rest/videos` |
| Headers | REST headers |
| Query params | `action=finalizeUpload` |
| Request | `finalizeUploadRequest` with `video`, `uploadToken`, `uploadedPartIds` (ETags, **same order as the instructions**) |
| Response | `200` |
| What it does | Joins the parts and starts processing |
| Doc link | [videos-api](https://learn.microsoft.com/en-us/linkedin/marketing/community-management/shares/videos-api) |

```json
{ "finalizeUploadRequest": { "video": "urn:li:video:<VIDEO_ID>", "uploadToken": "",
                             "uploadedPartIds": ["<ETAG_1>", "<ETAG_2>", "<ETAG_3>"] } }
```

```json
{ "status": 200 }
```

```bash
curl -sS -X POST "https://api.linkedin.com/rest/videos?action=finalizeUpload" \
  -H "Authorization: Bearer $ACCESS_TOKEN" \
  -H "Linkedin-Version: $LI_VERSION" \
  -H "X-Restli-Protocol-Version: 2.0.0" \
  -H "Content-Type: application/json" \
  --data "$(jq -Rn --arg v "$VIDEO_URN" --arg t "$UPLOAD_TOKEN" \
      '{finalizeUploadRequest:{video:$v, uploadToken:$t, uploadedPartIds:[inputs | select(length > 0)]}}' < "$WORK/etags.txt")" \
  -w 'HTTP %{http_code}\n'
```

### 4.17 Get video (status)

| Item | Detail |
|---|---|
| Method | GET |
| URL | `https://api.linkedin.com/rest/videos/{videoUrn}` (batch: `?ids=List(...)`) |
| Headers | REST headers |
| Query params | none for a single video |
| Request | none |
| Response | `id`, `owner`, `status`, `processingFailureReason`, `duration` (ms), `aspectRatioWidth`, `aspectRatioHeight`, `downloadUrl`, `thumbnail`, `captions` |
| What it does | Processing status |
| Doc link | [videos-api](https://learn.microsoft.com/en-us/linkedin/marketing/community-management/shares/videos-api) |

```json
{ "id": "urn:li:video:<VIDEO_ID>", "owner": "urn:li:organization:<ORG_ID>", "status": "AVAILABLE",
  "duration": 32066, "aspectRatioWidth": 16, "aspectRatioHeight": 9, "downloadUrl": "https://<...>" }
```

> [!WARNING]
> The Videos page does not say whether a `w_member_social`-only token may call this. The Images page says such a token cannot GET images. **Verify with a real token.**

```bash
n=0
while [ "$n" -lt 60 ]; do
  curl -sS "https://api.linkedin.com/rest/videos/$(urlencode "$VIDEO_URN")" \
    -H "Authorization: Bearer $ACCESS_TOKEN" \
    -H "Linkedin-Version: $LI_VERSION" \
    -H "X-Restli-Protocol-Version: 2.0.0" -o "$WORK/vstatus.json"
  STATUS="$(jq -r '.status // empty' "$WORK/vstatus.json")"
  echo "status=$STATUS"
  case "$STATUS" in AVAILABLE|PROCESSING_FAILED|"") break ;; esac
  n=$((n + 1)); sleep 10
done
jq . "$WORK/vstatus.json"
```

The 10 second interval and 10 minute cap are choices made here, not documented values. Each poll counts against the rate limit.

### Documents

### 4.18 Initialize document upload

| Item | Detail |
|---|---|
| Method | POST |
| URL | `https://api.linkedin.com/rest/documents` |
| Headers | REST headers |
| Query params | `action=initializeUpload` |
| Request | `initializeUploadRequest.owner` (required) |
| Response | `value.uploadUrl`, `value.uploadUrlExpiresAt`, `value.document` |
| What it does | Reserves a document URN |
| Doc link | [documents-api](https://learn.microsoft.com/en-us/linkedin/marketing/community-management/shares/documents-api) |

```json
{ "initializeUploadRequest": { "owner": "urn:li:person:<PERSON_ID>" } }
```

```json
{ "value": { "uploadUrlExpiresAt": 1765000000000, "uploadUrl": "https://www.linkedin.com/dms-uploads/<...>",
             "document": "urn:li:document:<DOCUMENT_ID>" } }
```

```bash
curl -sS -X POST "https://api.linkedin.com/rest/documents?action=initializeUpload" \
  -H "Authorization: Bearer $ACCESS_TOKEN" \
  -H "Linkedin-Version: $LI_VERSION" \
  -H "X-Restli-Protocol-Version: 2.0.0" \
  -H "Content-Type: application/json" \
  --data "$(jq -n --arg o "$AUTHOR" '{initializeUploadRequest:{owner:$o}}')" \
  -o "$WORK/doc.json" -w 'HTTP %{http_code}\n'
export DOC_UPLOAD_URL="$(jq -r '.value.uploadUrl' "$WORK/doc.json")"
export DOC_URN="$(jq -r '.value.document' "$WORK/doc.json")"
echo "$DOC_URN"
```

### 4.19 Upload document bytes

| Item | Detail |
|---|---|
| Method | PUT (the sample uses `curl --upload-file`) |
| URL | `value.uploadUrl` |
| Headers | `Authorization: Bearer <token>` |
| Query params | already in the URL |
| Request | file bytes (PDF, PPT, PPTX, DOC, DOCX) |
| Response | `201` |
| What it does | Stores the document |
| Doc link | [documents-api](https://learn.microsoft.com/en-us/linkedin/marketing/community-management/shares/documents-api) |

```json
{ "request": "binary file bytes, not JSON" }
```

```json
{ "status": 201, "body": "" }
```

```bash
curl -sS -X PUT "$DOC_UPLOAD_URL" \
  -H "Authorization: Bearer $ACCESS_TOKEN" \
  --upload-file "$DOC_FILE" -o /dev/null -w 'HTTP %{http_code}\n'
```

### 4.20 Get document (status)

| Item | Detail |
|---|---|
| Method | GET |
| URL | `https://api.linkedin.com/rest/documents/{documentUrn}` (batch: `?ids=List(...)`) |
| Headers | REST headers |
| Query params | none for a single document |
| Request | none |
| Response | `id`, `owner`, `status`, `downloadUrl`, `downloadUrlExpiresAt` |
| What it does | Processing status |
| Doc link | [documents-api](https://learn.microsoft.com/en-us/linkedin/marketing/community-management/shares/documents-api) |

```json
{ "id": "urn:li:document:<DOCUMENT_ID>", "owner": "urn:li:organization:<ORG_ID>", "status": "AVAILABLE",
  "downloadUrl": "https://media.licdn.com/<...>", "downloadUrlExpiresAt": 1765000000000 }
```

Whether a `w_member_social`-only token may call this is not stated.

```bash
curl -sS "https://api.linkedin.com/rest/documents/$(urlencode "$DOC_URN")" \
  -H "Authorization: Bearer $ACCESS_TOKEN" \
  -H "Linkedin-Version: $LI_VERSION" \
  -H "X-Restli-Protocol-Version: 2.0.0" | jq .
```

### Posts

All create calls share this shape. Success is `201` with an **empty body**; the post URN (`urn:li:share:...` or `urn:li:ugcPost:...`) is in the **`x-restli-id` response header**. Store it.

| Body field | Required | Values |
|---|---|---|
| `author` | yes | person or organization URN |
| `commentary` | yes | `little` text |
| `visibility` | yes | `PUBLIC`, `CONNECTIONS`, `LOGGED_IN`, `CONTAINER` |
| `distribution.feedDistribution` | yes | `MAIN_FEED`, `NONE` |
| `distribution.targetEntities` | no | targeting (audience must exceed 300) |
| `distribution.thirdPartyDistributionChannels` | no | empty array |
| `lifecycleState` | yes | only `PUBLISHED` on create |
| `isReshareDisabledByAuthor` | no | default `false` |
| `content` | no | exactly one of `media`, `multiImage`, `article`, `poll` |
| `reshareContext.parent` | reshare only | post URN |

No scheduling field is documented.

Response for 4.21 to 4.28:

```json
{ "status": 201, "headers": { "x-restli-id": "urn:li:share:<POST_ID>" }, "body": "" }
```

### 4.21 Create post: text only

| Item | Detail |
|---|---|
| Method | POST |
| URL | `https://api.linkedin.com/rest/posts` |
| Headers | REST headers |
| Query params | none |
| Request | base post without `content` |
| Response | `201`, `x-restli-id` |
| What it does | Publishes text |
| Doc link | [posts-api](https://learn.microsoft.com/en-us/linkedin/marketing/community-management/shares/posts-api) |

```json
{
  "author": "urn:li:person:<PERSON_ID>",
  "commentary": "Hello from social-publisher #test",
  "visibility": "PUBLIC",
  "distribution": { "feedDistribution": "MAIN_FEED", "targetEntities": [], "thirdPartyDistributionChannels": [] },
  "lifecycleState": "PUBLISHED",
  "isReshareDisabledByAuthor": false
}
```

Full copy-paste command (the later examples use the `create_post` helper from 2.4, which is this same call):

```bash
curl -sS -D - -X POST "https://api.linkedin.com/rest/posts" \
  -H "Authorization: Bearer $ACCESS_TOKEN" \
  -H "Linkedin-Version: $LI_VERSION" \
  -H "X-Restli-Protocol-Version: 2.0.0" \
  -H "Content-Type: application/json" \
  --data "$(base_post 'Hello from social-publisher #test')"
```

### 4.22 Create post: single image

| Item | Detail |
|---|---|
| Method | POST |
| URL | `https://api.linkedin.com/rest/posts` |
| Headers | REST headers |
| Query params | none |
| Request | `content.media.id` = image URN, optional `altText`, `title` |
| Response | `201`, `x-restli-id` |
| What it does | Publishes one image (run 4.9 and 4.10 first) |
| Doc link | [images-api](https://learn.microsoft.com/en-us/linkedin/marketing/community-management/shares/images-api) |

```json
{ "author": "urn:li:person:<PERSON_ID>", "commentary": "Photo post", "visibility": "PUBLIC",
  "distribution": { "feedDistribution": "MAIN_FEED", "targetEntities": [], "thirdPartyDistributionChannels": [] },
  "lifecycleState": "PUBLISHED", "isReshareDisabledByAuthor": false,
  "content": { "media": { "id": "urn:li:image:<IMAGE_ID>", "altText": "Description of the image" } } }
```

```bash
create_post "$(base_post 'Photo post' | jq --arg id "$IMAGE_URN" '.content={media:{id:$id, altText:"Description of the image"}}')"
```

### 4.23 Create post: multi-image

| Item | Detail |
|---|---|
| Method | POST |
| URL | `https://api.linkedin.com/rest/posts` |
| Headers | REST headers |
| Query params | none |
| Request | `content.multiImage.images[]` (2 to 20 of `{id, altText}`) |
| Response | `201`, `x-restli-id` |
| What it does | Publishes an image gallery, organic only |
| Doc link | [multiimage-post-api](https://learn.microsoft.com/en-us/linkedin/marketing/community-management/shares/multiimage-post-api) |

```json
{ "author": "urn:li:person:<PERSON_ID>", "commentary": "Gallery", "visibility": "PUBLIC",
  "distribution": { "feedDistribution": "MAIN_FEED", "targetEntities": [], "thirdPartyDistributionChannels": [] },
  "lifecycleState": "PUBLISHED", "isReshareDisabledByAuthor": false,
  "content": { "multiImage": { "images": [
      { "id": "urn:li:image:<IMAGE_ID_1>", "altText": "first" },
      { "id": "urn:li:image:<IMAGE_ID_2>", "altText": "second" } ] } } }
```

This uploads both files, then posts:

```bash
: > "$WORK/images.txt"
for f in "$IMAGE_FILE" "$IMAGE_FILE_2"; do
  curl -sS -X POST "https://api.linkedin.com/rest/images?action=initializeUpload" \
    -H "Authorization: Bearer $ACCESS_TOKEN" \
    -H "Linkedin-Version: $LI_VERSION" \
    -H "X-Restli-Protocol-Version: 2.0.0" \
    -H "Content-Type: application/json" \
    --data "$(jq -n --arg o "$AUTHOR" '{initializeUploadRequest:{owner:$o}}')" -o "$WORK/mi.json"
  curl -sS -X PUT "$(jq -r '.value.uploadUrl' "$WORK/mi.json")" \
    -H "Authorization: Bearer $ACCESS_TOKEN" --upload-file "$f" -o /dev/null -w 'upload HTTP %{http_code}\n'
  jq -r '.value.image' "$WORK/mi.json" >> "$WORK/images.txt"
done
IMAGES_JSON="$(jq -Rn '[inputs | {id: ., altText: "image"}]' < "$WORK/images.txt")"
create_post "$(base_post 'Gallery' | jq --argjson imgs "$IMAGES_JSON" '.content={multiImage:{images:$imgs}}')"
```

### 4.24 Create post: video

| Item | Detail |
|---|---|
| Method | POST |
| URL | `https://api.linkedin.com/rest/posts` |
| Headers | REST headers |
| Query params | none |
| Request | `content.media.id` = video URN, `title` |
| Response | `201`, `x-restli-id` |
| What it does | Publishes a video (run 4.12 to 4.17 first) |
| Doc link | [posts-api](https://learn.microsoft.com/en-us/linkedin/marketing/community-management/shares/posts-api) |

```json
{ "author": "urn:li:person:<PERSON_ID>", "commentary": "Video post", "visibility": "PUBLIC",
  "distribution": { "feedDistribution": "MAIN_FEED", "targetEntities": [], "thirdPartyDistributionChannels": [] },
  "lifecycleState": "PUBLISHED", "isReshareDisabledByAuthor": false,
  "content": { "media": { "id": "urn:li:video:<VIDEO_ID>", "title": "Video title" } } }
```

```bash
create_post "$(base_post 'Video post' | jq --arg id "$VIDEO_URN" '.content={media:{id:$id, title:"Video title"}}')"
```

### 4.25 Create post: document

| Item | Detail |
|---|---|
| Method | POST |
| URL | `https://api.linkedin.com/rest/posts` |
| Headers | REST headers |
| Query params | none |
| Request | `content.media.id` = document URN, `title` (**required**) |
| Response | `201`, `x-restli-id` |
| What it does | Publishes a swipeable document (run 4.18 and 4.19 first) |
| Doc link | [documents-api](https://learn.microsoft.com/en-us/linkedin/marketing/community-management/shares/documents-api) |

```json
{ "author": "urn:li:person:<PERSON_ID>", "commentary": "Slides", "visibility": "PUBLIC",
  "distribution": { "feedDistribution": "MAIN_FEED", "targetEntities": [], "thirdPartyDistributionChannels": [] },
  "lifecycleState": "PUBLISHED", "isReshareDisabledByAuthor": false,
  "content": { "media": { "id": "urn:li:document:<DOCUMENT_ID>", "title": "Example.pdf" } } }
```

```bash
create_post "$(base_post 'Slides' | jq --arg id "$DOC_URN" '.content={media:{id:$id, title:"Example.pdf"}}')"
```

### 4.26 Create post: article (link)

| Item | Detail |
|---|---|
| Method | POST |
| URL | `https://api.linkedin.com/rest/posts` |
| Headers | REST headers |
| Query params | none |
| Request | `content.article` with `source` and `title` (required), `description`, `thumbnail` (image URN), `thumbnailAltText` |
| Response | `201`, `x-restli-id` |
| What it does | Publishes a link card |
| Doc link | [article-ads-integrations](https://learn.microsoft.com/en-us/linkedin/marketing/integrations/ads/advertising-targeting/version/article-ads-integrations) |

> [!IMPORTANT]
> LinkedIn does **not scrape the URL**. Your service must supply the title, description and thumbnail (upload the thumbnail with 4.9 and 4.10).

```json
{ "author": "urn:li:person:<PERSON_ID>", "commentary": "Worth reading", "visibility": "PUBLIC",
  "distribution": { "feedDistribution": "MAIN_FEED", "targetEntities": [], "thirdPartyDistributionChannels": [] },
  "lifecycleState": "PUBLISHED", "isReshareDisabledByAuthor": false,
  "content": { "article": { "source": "https://your-domain.example/article", "title": "Article title",
      "description": "Short summary", "thumbnail": "urn:li:image:<IMAGE_ID>" } } }
```

```bash
create_post "$(base_post 'Worth reading' | jq --arg th "$IMAGE_URN" \
  '.content={article:{source:"https://your-domain.example/article", title:"Article title", description:"Short summary", thumbnail:$th}}')"
```

### 4.27 Create post: poll

| Item | Detail |
|---|---|
| Method | POST |
| URL | `https://api.linkedin.com/rest/posts` |
| Headers | REST headers |
| Query params | none |
| Request | `content.poll` with `question`, `options[]` (2 to 4 of `{text}`), `settings.duration` |
| Response | `201`, `x-restli-id` |
| What it does | Publishes a poll, organic only. Poll content cannot be updated |
| Doc link | [poll-post-api](https://learn.microsoft.com/en-us/linkedin/marketing/community-management/shares/poll-post-api) |

`duration`: `ONE_DAY`, `THREE_DAYS`, `SEVEN_DAYS`, `FOURTEEN_DAYS`. Polls may not ask about political opinions, health or other sensitive data. The author can see who voted for what.

```json
{ "author": "urn:li:person:<PERSON_ID>", "commentary": "Quick poll", "visibility": "PUBLIC",
  "distribution": { "feedDistribution": "MAIN_FEED", "targetEntities": [], "thirdPartyDistributionChannels": [] },
  "lifecycleState": "PUBLISHED", "isReshareDisabledByAuthor": false,
  "content": { "poll": { "question": "Which do you prefer?",
      "options": [ { "text": "Option A" }, { "text": "Option B" } ],
      "settings": { "duration": "THREE_DAYS" } } } }
```

```bash
create_post "$(base_post 'Quick poll' | jq '.content={poll:{question:"Which do you prefer?", options:[{text:"Option A"},{text:"Option B"}], settings:{duration:"THREE_DAYS"}}}')"
```

### 4.28 Create post: reshare

| Item | Detail |
|---|---|
| Method | POST |
| URL | `https://api.linkedin.com/rest/posts` |
| Headers | REST headers |
| Query params | none |
| Request | base post plus `reshareContext.parent`. `root` is read-only |
| Response | `201`, `x-restli-id` |
| What it does | Reshares a post with your commentary |
| Doc link | [posts-api](https://learn.microsoft.com/en-us/linkedin/marketing/community-management/shares/posts-api) |

```json
{ "author": "urn:li:person:<PERSON_ID>", "commentary": "Sharing this", "visibility": "PUBLIC",
  "distribution": { "feedDistribution": "MAIN_FEED", "targetEntities": [], "thirdPartyDistributionChannels": [] },
  "lifecycleState": "PUBLISHED", "isReshareDisabledByAuthor": false,
  "reshareContext": { "parent": "urn:li:share:<PARENT_ID>" } }
```

```bash
export PARENT_URN="urn:li:share:replace-with-post-id"
create_post "$(base_post 'Sharing this' | jq --arg p "$PARENT_URN" '.reshareContext={parent:$p}')"
```

### 4.29 Get a post

| Item | Detail |
|---|---|
| Method | GET |
| URL | `https://api.linkedin.com/rest/posts/{encodedPostUrn}` |
| Headers | REST headers |
| Query params | `viewContext` = `READER` (default) or `AUTHOR` (includes `DRAFT`, `PROCESSING` versions) |
| Request | none |
| Response | post object plus `id`, `createdAt`, `publishedAt`, `lastModifiedAt`, `lifecycleStateInfo` |
| What it does | Reads one post |
| Doc link | [posts-api](https://learn.microsoft.com/en-us/linkedin/marketing/community-management/shares/posts-api) |

Needs `r_organization_social` for page posts. For member posts it needs the closed `r_member_social`.

```json
{ "id": "urn:li:share:<POST_ID>", "author": "urn:li:organization:<ORG_ID>", "commentary": "text {hashtag|\\#|coding}",
  "visibility": "PUBLIC", "lifecycleState": "PUBLISHED",
  "distribution": { "feedDistribution": "MAIN_FEED", "thirdPartyDistributionChannels": [] },
  "lifecycleStateInfo": { "isEditedByAuthor": false }, "isReshareDisabledByAuthor": false,
  "createdAt": 1765000000000, "publishedAt": 1765000000000, "lastModifiedAt": 1765000000000 }
```

`lifecycleState` in responses: `DRAFT`, `PUBLISHED`, `PUBLISH_REQUESTED` (processing, publishes later), `PUBLISH_FAILED` (needs an edit to retry).

```bash
curl -sS "https://api.linkedin.com/rest/posts/$(urlencode "$POST_URN")?viewContext=AUTHOR" \
  -H "Authorization: Bearer $ACCESS_TOKEN" \
  -H "Linkedin-Version: $LI_VERSION" \
  -H "X-Restli-Protocol-Version: 2.0.0" | jq .
```

### 4.30 Batch get posts

| Item | Detail |
|---|---|
| Method | GET |
| URL | `https://api.linkedin.com/rest/posts?ids=List({urn},{urn})` |
| Headers | REST headers plus `X-RestLi-Method: BATCH_GET` |
| Query params | `ids`, optional `viewContext` |
| Request | none |
| Response | `results`, `statuses`, `errors` keyed by URN |
| What it does | Reads several posts. Not allowed in Community Management Development tier |
| Doc link | [posts-api](https://learn.microsoft.com/en-us/linkedin/marketing/community-management/shares/posts-api) |

```json
{ "ids": ["urn:li:share:<ID_1>", "urn:li:share:<ID_2>"] }
```

```json
{ "results": { "urn:li:share:<ID_1>": { "id": "urn:li:share:<ID_1>", "lifecycleState": "PUBLISHED" } },
  "statuses": {}, "errors": {} }
```

```bash
export POST_URN_2="urn:li:share:replace-with-post-id"
curl -sS -g "https://api.linkedin.com/rest/posts?ids=List($(urlencode "$POST_URN"),$(urlencode "$POST_URN_2"))" \
  -H "Authorization: Bearer $ACCESS_TOKEN" \
  -H "Linkedin-Version: $LI_VERSION" \
  -H "X-Restli-Protocol-Version: 2.0.0" \
  -H "X-RestLi-Method: BATCH_GET" | jq .
```

### 4.31 Find posts by author

| Item | Detail |
|---|---|
| Method | GET |
| URL | `https://api.linkedin.com/rest/posts` |
| Headers | REST headers plus `X-RestLi-Method: FINDER` |
| Query params | `q=author`, `author` (encoded URN), `viewContext`, `start` (default 0), `count` (default 10, max 100), `sortBy` = `LAST_MODIFIED` (default) or `CREATED` |
| Request | none |
| Response | `elements[]`, `paging` |
| What it does | Lists an author's posts |
| Doc link | [posts-api](https://learn.microsoft.com/en-us/linkedin/marketing/community-management/shares/posts-api) |

```json
{ "q": "author", "author": "urn:li:organization:<ORG_ID>", "count": 10, "sortBy": "LAST_MODIFIED" }
```

```json
{ "paging": { "start": 0, "count": 10, "links": [] },
  "elements": [ { "id": "urn:li:share:<POST_ID>", "author": "urn:li:organization:<ORG_ID>", "commentary": "" } ] }
```

A page can hold fewer than `count` items even when more exist; follow `paging.links`.

```bash
curl -sS "https://api.linkedin.com/rest/posts?q=author&author=$(urlencode "$AUTHOR")&count=10&sortBy=LAST_MODIFIED" \
  -H "Authorization: Bearer $ACCESS_TOKEN" \
  -H "Linkedin-Version: $LI_VERSION" \
  -H "X-Restli-Protocol-Version: 2.0.0" \
  -H "X-RestLi-Method: FINDER" | jq .
```

### 4.32 Update a post

| Item | Detail |
|---|---|
| Method | POST |
| URL | `https://api.linkedin.com/rest/posts/{encodedPostUrn}` |
| Headers | REST headers plus `X-RestLi-Method: PARTIAL_UPDATE` |
| Query params | none |
| Request | `patch.$set` with `commentary`, `contentCallToActionLabel`, `contentLandingPage`, `lifecycleState`; `patch.adContext.$set` with `dscName`, `dscStatus` |
| Response | `204` |
| What it does | Edits those fields only. Media, visibility and author cannot be changed |
| Doc link | [posts-api](https://learn.microsoft.com/en-us/linkedin/marketing/community-management/shares/posts-api) |

```json
{ "patch": { "$set": { "commentary": "Updated text" } } }
```

```json
{ "status": 204 }
```

```bash
curl -sS -X POST "https://api.linkedin.com/rest/posts/$(urlencode "$POST_URN")" \
  -H "Authorization: Bearer $ACCESS_TOKEN" \
  -H "Linkedin-Version: $LI_VERSION" \
  -H "X-Restli-Protocol-Version: 2.0.0" \
  -H "X-RestLi-Method: PARTIAL_UPDATE" \
  -H "Content-Type: application/json" \
  --data "$(jq -n --arg t "$(little_escape 'Updated text')" '{patch:{"$set":{commentary:$t}}}')" \
  -w 'HTTP %{http_code}\n'
```

### 4.33 Delete a post

| Item | Detail |
|---|---|
| Method | DELETE |
| URL | `https://api.linkedin.com/rest/posts/{encodedPostUrn}` |
| Headers | REST headers plus `X-RestLi-Method: DELETE` |
| Query params | none |
| Request | none |
| Response | `204`, also for an already deleted post (idempotent) |
| What it does | Removes the post. No batch delete |
| Doc link | [posts-api](https://learn.microsoft.com/en-us/linkedin/marketing/community-management/shares/posts-api) |

```json
{ "request": "no body" }
```

```json
{ "status": 204 }
```

```bash
curl -sS -X DELETE "https://api.linkedin.com/rest/posts/$(urlencode "$POST_URN")" \
  -H "Authorization: Bearer $ACCESS_TOKEN" \
  -H "Linkedin-Version: $LI_VERSION" \
  -H "X-Restli-Protocol-Version: 2.0.0" \
  -H "X-RestLi-Method: DELETE" -w 'HTTP %{http_code}\n'
```

### Engagement (optional, brief)

> [!NOTE]
> These need `w_member_social_feed` or `w_organization_social_feed` (Community Management). Other pages say `w_member_social` also covers commenting and liking; the Comments and Reactions pages list only the `_feed` scopes.

### 4.34 Comments

| Item | Detail |
|---|---|
| Method | POST (create), DELETE (delete) |
| URL | `/rest/socialActions/{postUrn}/comments` and `/rest/socialActions/{postUrn}/comments/{commentId}` |
| Headers | REST headers |
| Query params | on delete: `actor` (only for organization comments) |
| Request | `actor`, `message.text` (required); `content` (image), `parentComment` (reply); `object` |
| Response | comment object with `id` and `commentUrn`; `x-restli-id` header |
| What it does | Comment on a post |
| Doc link | [comments-api](https://learn.microsoft.com/en-us/linkedin/marketing/community-management/shares/comments-api) |

Comment text is **not** `little` text; mentions use `message.attributes[]` (`start`, `length`, `value`). Creation has a short per-member one-minute throttle (`429`). The maximum comment length is not documented.

```json
{ "actor": "urn:li:person:<PERSON_ID>", "object": "urn:li:share:<POST_ID>", "message": { "text": "Thanks all" } }
```

```json
{ "id": "<COMMENT_ID>", "commentUrn": "urn:li:comment:(urn:li:activity:<ACTIVITY_ID>,<COMMENT_ID>)",
  "actor": "urn:li:person:<PERSON_ID>", "message": { "text": "Thanks all", "attributes": [] } }
```

```bash
curl -sS -X POST "https://api.linkedin.com/rest/socialActions/$(urlencode "$POST_URN")/comments" \
  -H "Authorization: Bearer $ACCESS_TOKEN" \
  -H "Linkedin-Version: $LI_VERSION" \
  -H "X-Restli-Protocol-Version: 2.0.0" \
  -H "Content-Type: application/json" \
  --data "$(jq -n --arg a "$AUTHOR" --arg o "$POST_URN" '{actor:$a, object:$o, message:{text:"Thanks all"}}')" \
  -o "$WORK/comment.json" -w 'HTTP %{http_code}\n'
export COMMENT_ID="$(jq -r '.id // empty' "$WORK/comment.json")"
```

```bash
ACTOR_PARAM=""
case "$AUTHOR" in urn:li:organization:*) ACTOR_PARAM="?actor=$(urlencode "$AUTHOR")" ;; esac
curl -sS -X DELETE "https://api.linkedin.com/rest/socialActions/$(urlencode "$POST_URN")/comments/$COMMENT_ID$ACTOR_PARAM" \
  -H "Authorization: Bearer $ACCESS_TOKEN" \
  -H "Linkedin-Version: $LI_VERSION" \
  -H "X-Restli-Protocol-Version: 2.0.0" -w 'HTTP %{http_code}\n'
```

### 4.35 Reactions

| Item | Detail |
|---|---|
| Method | POST (create), DELETE (remove) |
| URL | `/rest/reactions?actor={urn}` and `/rest/reactions/(actor:{urn},entity:{urn})` |
| Headers | REST headers |
| Query params | `actor` on create |
| Request | `root` (URN, not encoded), `reactionType` |
| Response | `201` on create, `204` on delete |
| What it does | React to a post or comment |
| Doc link | [reactions-api](https://learn.microsoft.com/en-us/linkedin/marketing/community-management/shares/reactions-api) |

`reactionType`: `LIKE`, `PRAISE`, `EMPATHY`, `INTEREST`, `APPRECIATION`, `ENTERTAINMENT` (`MAYBE` returns `400`).

```json
{ "root": "urn:li:share:<POST_ID>", "reactionType": "LIKE" }
```

```json
{ "id": "urn:li:reaction:(urn:li:person:<PERSON_ID>,urn:li:activity:<ACTIVITY_ID>)", "reactionType": "LIKE" }
```

```bash
curl -sS -X POST "https://api.linkedin.com/rest/reactions?actor=$(urlencode "$AUTHOR")" \
  -H "Authorization: Bearer $ACCESS_TOKEN" \
  -H "Linkedin-Version: $LI_VERSION" \
  -H "X-Restli-Protocol-Version: 2.0.0" \
  -H "Content-Type: application/json" \
  --data "$(jq -n --arg r "$POST_URN" '{root:$r, reactionType:"LIKE"}')" -w '\nHTTP %{http_code}\n'
```

```bash
curl -sS -g -X DELETE "https://api.linkedin.com/rest/reactions/(actor:$(urlencode "$AUTHOR"),entity:$(urlencode "$POST_URN"))" \
  -H "Authorization: Bearer $ACCESS_TOKEN" \
  -H "Linkedin-Version: $LI_VERSION" \
  -H "X-Restli-Protocol-Version: 2.0.0" -w 'HTTP %{http_code}\n'
```

### The `commentary` field: `little` text format

`commentary` is not plain text. These characters are **reserved** and each must be escaped with a backslash to appear literally, even when not used as markup:

```text
|  {  }  @  [  ]  (  )  <  >  #  \  *  _  ~
```

| You want | Send (the string value) | In JSON source |
|---|---|---|
| Literal `(ok)` | `\(ok\)` | `"\\(ok\\)"` |
| Literal `snake_case` | `snake\_case` | `"snake\\_case"` |
| Bullet with `*` | `\* item` | `"\\* item"` |
| Hashtag | `#coding` or `{hashtag\|\#\|coding}` | `"#coding"` |
| Mention a page | `@[Exact Page Name](urn:li:organization:123)` | same |
| Mention a member | `@[Name](urn:li:person:abc)` | same |

- Mention text must match the entity name, **case-sensitive**, or it shows as plain text. A page needs its full name; a member may match first, last or full name.
- A hashtag is `#` followed by a single word. On read, it comes back as `{hashtag|\#|word}`.
- `little_escape` in 2.4 escapes everything except `#`, so hashtags keep working. It also breaks mentions, so build mention elements separately and escape only the surrounding text. A literal `#` that is not a hashtag should be sent as `\#`.
- Newlines are sent as `\n` in JSON.

---

## 5. Input limits

"Not documented" means no value was found on the pages read. Do not invent one; surface LinkedIn's error.

| Field | Required | Type | Maximum | Allowed values / rules |
|---|---|---|---|---|
| `author` / `owner` | yes | URN | URNs up to 255 chars | `urn:li:person:{id}`, `urn:li:organization:{id}` |
| `commentary` | yes | `little` string | **not documented** (error `FIELD_LENGTH_TOO_LONG` exists) | reserved characters escaped |
| `visibility` | yes | enum | | `PUBLIC`, `CONNECTIONS`, `LOGGED_IN`, `CONTAINER` |
| `feedDistribution` | yes | enum | | `MAIN_FEED`, `NONE` |
| targeting audience | no | object | audience must be over 300 | organization followers |
| `lifecycleState` | yes | enum | | `PUBLISHED` on create |
| image file | | bytes | **under 36,152,320 pixels**; byte size not documented | JPG, PNG, GIF (GIF up to 250 frames) |
| image `altText` | no | string | 4,086 (under 120 recommended) | |
| multi-image count | yes | array | 2 to 20 | image URNs only |
| video length | | | 3 seconds to 30 minutes | |
| video size | yes (`fileSizeBytes`) | long | **500 MB** in the specification section; **5 GB** in the schema table. Use 500 MB. Minimum 75 KB | |
| video format | | | | MP4 |
| video part | | bytes | byte ranges given by the API (4 MiB in samples) | |
| captions | no | file | one per video | SRT, English only |
| thumbnail | no | image | not documented | |
| video upload URL lifetime | | | typically 30 days | |
| document file | | bytes | 100 MB and 300 pages | PPT, PPTX, DOC, DOCX, PDF |
| `content.media.title` | yes for documents | string | not documented | |
| article `source` | yes | URL | not documented | |
| article `title` | yes | string | less than 400 | |
| article `description` | no | string | less than 4,086 | |
| article `thumbnailAltText` | no | string | less than 4,086 | |
| article `thumbnail` | no | image URN | | |
| poll `question` | yes | string | 140 | |
| poll `options` | yes | array | 2 to 4 | |
| poll option `text` | yes | string | 30 | |
| poll `duration` | yes | enum | | `ONE_DAY`, `THREE_DAYS`, `SEVEN_DAYS`, `FOURTEEN_DAYS` |
| poll `voteSelectionType` | no | enum | | `SINGLE_VOTE` (multiple is "later") |
| poll `isVoterVisibleToAuthor` | no | boolean | | only `true`; `false` returns `400` |
| finder `count` | no | int | 100 (default 10) | |
| authorization `code` | | | lives 30 minutes | single use is not stated |
| access token | | string | plan for 1000+ chars | 60 days |
| refresh token | | string | plan for 1000+ chars | 365 days, partners only |

---

## 6. Errors, rate limits, retries

### Error body

```json
{ "message": "Empty oauth2_access_token", "serviceErrorCode": 401, "status": 401 }
```

Some endpoints also return `code`, `errorDetailType`, `errorDetails`. Parse all fields as optional. Log `x-li-uuid` / `x-li-request-id` response headers for support, never the token.

### Status codes

| Status | Typical code or message | Cause | Action |
|---|---|---|---|
| 400 | `MISSING_FIELD`, `INVALID_VALUE_FOR_FIELD`, `FIELD_LENGTH_TOO_LONG`, `INVALID_URN_TYPE`, `INVALID_URN_ID`, `INVALID_VALUE_BLANK_FIELD`, `VERSION_MISSING` | bad request | fail, show to user; do not retry |
| 400 | `MEDIA_ASSET_WAITING_UPLOAD`, `MEDIA_ASSET_PROCESSING_FAILED`, `EXPIRED_UPLOAD_URL`, `UPDATING_ASSET_FAILED` | media state | wait, or restart the upload |
| 401 | empty, invalid, expired or revoked token | auth | mark account "reconnect needed" |
| 403 | `ACCESS_DENIED` | scope, product or Page role | fail; re-check roles |
| 404 | `NOT_FOUND` | wrong URN, or restricted API | fail |
| 405, 411 | method not allowed, length required | client bug | fix; an empty POST needs `Content-Length` |
| 409 | `CONFLICT` | write conflict | retry |
| 413, 415 | too large, unsupported type | upload | fail |
| 422 | `UNPROCESSABLE_ENTITY` | semantic error | fail |
| 426 | `NONEXISTENT_VERSION` | sunset version header | upgrade the version |
| 429 | `TOO_MANY_REQUESTS` | rate limit | back off; daily limits reset at 00:00 UTC |
| 500, 503, 504 | server side | transient | retry with backoff, but see below. A token verification failure can also appear as 500 |

### Rate limits

| Source | Per member per day | Per app per day |
|---|---|---|
| Share on LinkedIn page | 150 requests | 100,000 requests |
| Community Management Development tier | 100 per 24 h | 500 per 24 h |
| Community Management Standard tier | no restrictions stated | no restrictions stated |
| Other endpoints | not published; see the portal **Analytics** tab | same |

The portal emails admins at 75% of the app limit (1 to 2 hours late). No `Retry-After` header is documented.

> [!WARNING]
> One video publish costs many calls (initialize, finalize, several status polls, create). A 100-call daily member budget goes quickly. Whether byte uploads to `dms-uploads` URLs count is not documented.

### Retry rules (design recommendation, not from LinkedIn)

| Operation | Safe to retry? | Rule |
|---|---|---|
| GET | yes | exponential backoff with jitter |
| initialize upload | yes | orphaned URNs are harmless to the feed |
| PUT part | yes | same range, same URL, keep the new ETag |
| finalize | check first | GET status before repeating |
| **POST /rest/posts** | **no, not blindly** | retry only on a definite rejection (4xx such as 409 or 429). On timeout or 5xx, mark the job `UNKNOWN` and ask the user |
| PARTIAL_UPDATE | yes | same value |
| DELETE | yes | documented idempotent |

---

## 7. Concerns and design implications

| # | Concern | What the service should do |
|---|---|---|
| 1 | **File push only.** Images, video, documents and article thumbnails are uploaded as bytes. Only the article `source` is a URL, and it is not scraped | Stream files from our storage to LinkedIn. Add title, description and thumbnail fields for link posts. Read byte ranges, do not load a whole video in memory |
| 2 | **Profile vs organization** are different products, scopes and probably different apps | Model a LinkedIn "destination" (author URN, app/client, token) separately from the user. Support a client ID/secret per app. Person IDs differ between apps, so do not use them as a global user key |
| 3 | **60-day re-login** for self-serve apps | Store `expires_at`, warn the user about 7 days before, offer one-click reconnect (consent is skipped while the token is valid and the member is logged in to LinkedIn). Scheduled posts beyond the expiry must be flagged |
| 4 | **Duplicate-post risk** | One job row per (content, destination) with a state machine; record "create sent" before calling; store `x-restli-id` immediately; never auto-retry an ambiguous create. Member posts cannot be listed, so reconciliation is manual |
| 5 | **Write-only member token** | Do not depend on GET posts or images for personal profiles. Verify whether GET video works |
| 6 | **Async media** | Upload and publishing must be a background job with states `UPLOADING`, `PROCESSING`, `PUBLISHING`. A post may also return later as `PUBLISH_REQUESTED` or `PUBLISH_FAILED` |
| 7 | **Version sunset** | Keep `Linkedin-Version` in configuration, upgrade at least yearly, alert on `426` |
| 8 | **Token storage** | Encrypt access and refresh tokens; size columns for 1000+ characters plaintext before encryption; store `expires_at` and granted `scope`; delete on disconnect |
| 9 | **Scope changes invalidate tokens** | Decide the scope set per app early; adding a scope forces every user to reconnect |
| 10 | **Data storage rules** (Marketing API program) | Person IDs/URNs and post IDs: no limit. Member social activity read **from LinkedIn**: 48 hours. Organization social activity: six weeks (six months for authenticated organizations). Other members' profiles: 24-hour cache. Content the user gave us is not covered by these limits. Member data must not be exported or combined for sales or ads |
| 11 | **Rate limits** | Count calls per member and app; queue and spread; poll video status with backoff |
| 12 | **Escaping** | Escape `little` characters in the adapter, never in the stored caption; keep hashtags working; support mentions as structured input if needed |

### Observations on the current adapter

From reading `LinkedInAdapter.java` (not changed, not run):

| Observation | Why it matters |
|---|---|
| The video status URL uses `UriUtils.encodePathSegment`, which leaves `:` unencoded | The docs require URNs to be percent-encoded (`%3A`) |
| It polls `GET /rest/videos/...` with a token scoped `openid profile w_member_social` | Permission for that call is unconfirmed (4.17) |
| Caption limit of 3000 characters | No maximum appears in the pages read |
| `#` is never escaped | A literal `#` that is not a hashtag should be escaped |
| It posts to personal profiles only; no documents, multi-image, article or poll | Gap against this reference |

---

## 8. Gaps and conflicts in the documentation

| Topic | Finding |
|---|---|
| Token revocation | No endpoint documented |
| `/rest/posts` with a self-serve app | The "Share on LinkedIn" page (last updated 2023) documents the older `/v2/ugcPosts` and `/v2/assets`. The versioned Posts, Images and Videos pages list `w_member_social` but sit in the Marketing docs, which also say the Posts API replaces ugcPosts. No page states outright that a self-serve-only app may call `/rest/posts`. **Test it** |
| `sub` vs person ID | The docs point to OIDC sign-in to get the Person URN, but do not literally state `sub` equals the person ID |
| `commentary` maximum | Not documented |
| Video maximum size | 500 MB (specification) vs 5 GB (schema) |
| Video part size | `4194303` in prose vs 4,194,304-byte ranges in samples |
| Content admin role name | `CONTENT_ADMINISTRATOR` vs `CONTENT_ADMIN` |
| ACL field name | `organization` vs `organizationTarget` |
| Comment / like scope | `w_member_social` (several pages) vs `w_member_social_feed` (Comments, Reactions) |
| Version header name | `Linkedin-Version` everywhere; the error-handling page calls it `X-LinkedIn-Version`. Use `Linkedin-Version` |
| Refresh request errors | The error table lists a missing `redirect_uri`, the parameter table does not include it |
| `refresh_token_expires_in` | Described as seconds; the sample values (`525600`, equal to minutes in a year) do not look like seconds |
| `scope` delimiter | Token docs say space-delimited; the introspection sample is comma-separated. Accept both |
| Delete permission for members | Not stated per operation; expected under `w_member_social` but unverified |
| App creation form, Page verification steps | Portal and Help Center content, not on learn.microsoft.com |
| GET document permission for members | Not stated |
| Duplicate-content rejection, scheduling, idempotency key | Nothing documented |

None of the curl commands in this file has been run against LinkedIn. They follow the documented requests and have been checked for shell syntax only.
