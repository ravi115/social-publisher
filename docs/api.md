# API

**Status: built.** Base URL: `https://<your domain>/social-publisher`. Every call needs `X-API-Key`. The same contract is in `rest-base/src/main/resources/social-publisher.yaml` (Swagger).

This is the only way to set client IDs and secrets. Responses never contain `client_secret`.

| Method | Path | Does |
|---|---|---|
| POST | `/api/platforms` | Register a platform |
| GET | `/api/platforms` | List registered platforms |
| GET | `/api/platforms/supported` | List every platform the app supports, and what each can do |
| GET | `/api/platforms/name/{platform}` | Get a registered platform by name |
| GET | `/api/platforms/{id}` | Get a registered platform by ID |
| PUT | `/api/platforms/{id}` | Replace its `app_config` |
| PUT | `/api/platforms/{id}/status` | Disable or enable it |
| DELETE | `/api/platforms/{id}` | Delete the registration |

**Platform names are accepted in any case** (`youtube`, `YouTube`, `YOUTUBE`). They are stored and returned in capitals: `YOUTUBE`, `LINKEDIN`, `INSTAGRAM`.

## Platform registration

### Register
```http
POST /api/platforms
X-API-Key: <key>
Content-Type: application/json
```
**Request** (`app_config` keys per platform: [database](database.md#app_config))
```json
{
  "platform": "LINKEDIN",
  "app_config": {
    "client_id": "...",
    "client_secret": "...",
    "scope": "openid profile w_member_social",
    "Linkedin-Version": "202611",
    "X-Restli-Protocol-Version": "2.0.0"
  }
}
```
**Response** `201`
```json
{
  "id": "3f2b8c1e-5d4a-4e7f-9a10-2b6c8d0e1f23",
  "platform": "LINKEDIN",
  "callback_url": "https://<your domain>/social-publisher/callback/linkedin",
  "enabled": true,
  "app_config": {
    "client_id": "...",
    "scope": "openid profile w_member_social",
    "Linkedin-Version": "202611",
    "X-Restli-Protocol-Version": "2.0.0"
  },
  "created_at": "2026-12-15T18:00:00Z",
  "updated_at": "2026-12-15T18:00:00Z"
}
```
`callback_url` is what you register in the platform's developer portal.

### List
```http
GET /api/platforms
X-API-Key: <key>
```
**Response** `200`: an array of the object above.

### List supported platforms
```http
GET /api/platforms/supported
X-API-Key: <key>
```
**Response** `200`
```json
[
  { "platform": "YOUTUBE", "registered": false,
    "app_config": { "client_id": "", "client_secret": "", "scope": "" },
    "post_types": ["VIDEO"], "operations": ["PUBLISH", "GET", "DELETE"] },
  { "platform": "LINKEDIN", "registered": true,
    "app_config": { "client_id": "", "client_secret": "", "scope": "", "Linkedin-Version": "", "X-Restli-Protocol-Version": "" },
    "post_types": ["TEXT", "IMAGE", "CAROUSEL", "VIDEO"], "operations": ["PUBLISH", "DELETE"] },
  { "platform": "INSTAGRAM", "registered": false,
    "app_config": { "client_id": "", "client_secret": "", "config_id": "", "api_version": "" },
    "post_types": ["IMAGE", "REEL", "CAROUSEL", "STORY"], "operations": ["PUBLISH", "GET"] }
]
```
| Field | Meaning |
|---|---|
| `registered` | Whether this installation has stored app credentials for the platform |
| `app_config` | The keys to send when registering, with empty values |
| `post_types` | What can be posted: `TEXT`, `IMAGE`, `CAROUSEL` (several items in one post), `VIDEO`, `REEL`, `STORY` |
| `operations` | What we can do with a post on that platform: `PUBLISH`, `GET`, `DELETE` |

`post_types` and `operations` come from the code: each platform's definition lists what it offers. You do not register them, and they are not stored in the database. Posting itself is a later part.

Once a platform is registered, its entry also has `enabled` and, when disabled, `message`.

### Get by name
```http
GET /api/platforms/name/LINKEDIN
X-API-Key: <key>
```
**Response** `200`: the same object as Register returns. `404` if that platform is not registered.

### Get by ID
```http
GET /api/platforms/{id}
X-API-Key: <key>
```
**Response** `200`: the object above.

### Update
```http
PUT /api/platforms/{id}
X-API-Key: <key>
Content-Type: application/json
```
**Request:** the whole `app_config`, including `client_secret`.
```json
{ "app_config": { "client_id": "...", "client_secret": "...", "scope": "https://www.googleapis.com/auth/youtube.force-ssl" } }
```
**Response** `200`: the updated object.

### Disable or enable
For a platform that is temporarily not working. The registration and accounts are kept.
```http
PUT /api/platforms/{id}/status
X-API-Key: <key>
Content-Type: application/json
```
**Request**
```json
{ "enabled": false, "message": "LinkedIn is down. We are working on it." }
```
`message` is optional, up to 255 characters. Without it: `<PLATFORM> is currently unavailable. We are working on it.`
**Response** `200`: the updated object, with `enabled` and `message`. Sending `{ "enabled": true }` turns it back on and clears the message.

While a platform is disabled:

| Action | Result |
|---|---|
| Start a sign-in | `503` with the message |
| Return from a sign-in already in progress | Redirect to `?error=unavailable` |
| Page | Shows the message; **Connect** is greyed out |
| List, get and disconnect accounts; get, update and delete the registration | Work as usual |
| Posting (later part) | `503` with the message |

It is a manual switch: the app does not detect outages by itself.

### Delete
```http
DELETE /api/platforms/{id}
X-API-Key: <key>
```
**Response** `204`

### Errors
| Status | When |
|---|---|
| `400` | Unknown platform name, or a required `app_config` key is missing |
| `401` | Missing or wrong `X-API-Key` |
| `404` | No registration with that ID or name |
| `409` | That platform is already registered; or deleting one that has accounts |
| `500` | Any unexpected error, on every endpoint |
| `503` | The platform is disabled; `detail` is its message |

**`401`** is returned by a filter before the request reaches any controller:
```json
{ "title": "Unauthorized", "status": 401, "detail": "Missing or wrong X-API-Key" }
```

**Every `500` has the same body.** The cause and stack trace go to the log only.
```json
{ "title": "Internal Server Error", "status": 500,
  "detail": "Something went wrong. Please contact social publisher at social-publisher@gmail.com" }
```

## Sign-in and accounts

| Method | Path | API key | Does |
|---|---|---|---|
| POST | `/api/platforms/{platform}/connect` | yes | Start a sign-in |
| GET | `/callback/{platform}` | no | The platform returns the user here |
| GET | `/api/accounts` | yes | List connected accounts |
| GET | `/api/accounts/{id}` | yes | Get one account |
| DELETE | `/api/accounts/{id}` | yes | Disconnect |

### Start a sign-in
```http
POST /api/platforms/INSTAGRAM/connect
X-API-Key: <key>
```
**Response** `200`
```http
Set-Cookie: oauth_state=<state>; HttpOnly; Secure; SameSite=Lax
```
```json
{ "authorization_url": "https://www.facebook.com/dialog/oauth?client_id=...&config_id=...&state=..." }
```
The page then sends the browser to `authorization_url`. `404` if the platform is not registered.

### Callback
```http
GET /callback/instagram?code=<code>&state=<state>
```
**Response** `302` back to the UI (`APP_UI_URL`), with `platform=<NAME>` added to the query:

| Result | Location |
|---|---|
| Connected | `/?connected=INSTAGRAM` |
| User cancelled | `/?error=cancelled` |
| Unknown, expired or reused `state`, or cookie does not match | `/?error=expired` |
| A needed permission was not granted | `/?error=permissions` |
| The platform rejected the sign-in | `/?error=platform` |
| Unexpected error (the page shows the `500` message) | `/?error=server` |
| The platform is disabled (the page shows its message) | `/?error=unavailable` |

### List accounts
```http
GET /api/accounts?platform=INSTAGRAM
X-API-Key: <key>
```
`platform` is optional. **Response** `200`
```json
[
  {
    "id": "9b1c2d3e-4f50-4a61-8b72-93a4b5c6d7e8",
    "platform": "INSTAGRAM",
    "external_id": "17841400000000000",
    "username": "example.account",
    "display_name": "Example",
    "picture_url": "https://...",
    "scopes": ["instagram_basic", "instagram_content_publish"],
    "token_issued_at": "2026-12-15T18:00:00Z",
    "expires_at": null,
    "status": "CONNECTED",
    "created_at": "2026-12-15T18:00:00Z",
    "updated_at": "2026-12-15T18:00:00Z"
  }
]
```
`status`: `CONNECTED`, or `EXPIRED` when the token has expired and there is no refresh token. Tokens are never returned.

### Get one account
```http
GET /api/accounts/{id}
X-API-Key: <key>
```
**Response** `200`: one object as above. `404` if unknown.

### Disconnect
```http
DELETE /api/accounts/{id}
X-API-Key: <key>
```
**Response** `204`. Deletes our stored tokens and details. To withdraw access at the platform too, the user removes the app in that platform's settings.

## The UI
A separate container ([Docker](docker.md)) serves the UI at `/` and passes `/social-publisher/*` to the API, so both have one address. It asks for the API key and keeps it in the browser tab.

| Part | Does |
|---|---|
| Connect apps | A card per platform with **Connect** (greyed out, with the message, if disabled); connected accounts with **Disconnect** |
| Admin | Register, change, disable, enable and delete a platform; shows its callback URL |
