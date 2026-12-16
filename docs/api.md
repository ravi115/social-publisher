# Platform registration API

**Status: for review, not built.** Base URL: `https://<your domain>/social-publisher`. Every call needs `X-API-Key`. The same contract is in `rest-base/src/main/resources/social-publisher.yaml` (Swagger).

This is the only way to set client IDs and secrets. Responses never contain `client_secret`.

| Method | Path | Does |
|---|---|---|
| POST | `/api/platforms` | Register a platform |
| GET | `/api/platforms` | List registered platforms |
| GET | `/api/platforms/supported` | List every platform the app supports, and what each can do |
| GET | `/api/platforms/name/{platform}` | Get a registered platform by name |
| GET | `/api/platforms/{id}` | Get a registered platform by ID |
| PUT | `/api/platforms/{id}` | Replace its `app_config` |
| DELETE | `/api/platforms/{id}` | Delete the registration |

**Platform names are case sensitive:** `YOUTUBE`, `LINKEDIN`, `INSTAGRAM`. `youtube` or `YouTube` is rejected with `400`.

## Register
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

## List
```http
GET /api/platforms
X-API-Key: <key>
```
**Response** `200`: an array of the object above.

## List supported platforms
```http
GET /api/platforms/supported
X-API-Key: <key>
```
**Response** `200`
```json
[
  { "platform": "YOUTUBE", "registered": false,
    "required_config": ["client_id", "client_secret", "scope"],
    "post_types": ["VIDEO"], "can_get": true, "can_delete": true },
  { "platform": "LINKEDIN", "registered": true,
    "required_config": ["client_id", "client_secret", "scope", "Linkedin-Version", "X-Restli-Protocol-Version"],
    "post_types": ["TEXT", "IMAGE", "MULTI_IMAGE", "VIDEO"], "can_get": false, "can_delete": true },
  { "platform": "INSTAGRAM", "registered": false,
    "required_config": ["client_id", "client_secret", "config_id", "api_version"],
    "post_types": ["IMAGE", "REEL", "CAROUSEL", "STORY"], "can_get": true, "can_delete": false }
]
```
`post_types`, `can_get` and `can_delete` describe each platform; posting itself is a later part.

## Get by name
```http
GET /api/platforms/name/LINKEDIN
X-API-Key: <key>
```
**Response** `200`: the same object as Register returns. `404` if that platform is not registered.

## Get by ID
```http
GET /api/platforms/{id}
X-API-Key: <key>
```
**Response** `200`: the object above.

## Update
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

## Delete
```http
DELETE /api/platforms/{id}
X-API-Key: <key>
```
**Response** `204`

## Errors
| Status | When |
|---|---|
| `400` | Unknown platform name (including wrong case), or a required `app_config` key is missing |
| `401` | Missing or wrong `X-API-Key` |
| `404` | No registration with that ID or name |
| `409` | That platform is already registered |
