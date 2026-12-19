# Web UI

The UI is a React app served at `https://<host>/`. It only calls the [API](../api.md); everything it does can also be done with the API.

## Two roles
| Who | Screen | Purpose |
|---|---|---|
| Owner (installs and runs the app) | **Admin** | Registers each platform's developer app once |
| Person | **Connect apps** | Signs in to their own accounts |

## 1. Enter the API key
**What you see:** "Enter your API key".
**Click:** type the `APP_API_KEY` of the installation, then **Continue**.
**Backend:** `GET /api/platforms/supported` with the key in `X-API-Key`. A wrong key gives `401` ("That key is not correct").
**Why:** every API call needs the key. The UI keeps it in the browser tab only (session storage). **Forget key** removes it.

## 2. Admin: register a platform (once per platform)
**Click:** **Admin** > the platform card > **Register**.
**Fill in:** the fields shown for that platform, for example `client_id`, `client_secret`, plus `scope`, `config_id` or `api_version` where the platform needs them. Then **Save**.

| Platform | Fields |
|---|---|
| YouTube | `client_id`, `client_secret`, `scope` |
| LinkedIn | `client_id`, `client_secret`, `scope`, `Linkedin-Version`, `X-Restli-Protocol-Version` |
| Instagram | `client_id` (Meta App ID), `client_secret`, `config_id`, `api_version` |

**Backend:** `POST /api/platforms`. The details are saved in the database (`platform_registration`); `client_secret` is stored encrypted. The card then shows the **Callback URL** and the badge **Enabled**.
**Why:** the saved details are what the app uses every time someone connects: they identify our developer app to the platform. The callback URL must be added in that platform's developer portal.

| Click | Backend | Why |
|---|---|---|
| **Change credentials** > **Save** | `PUT /api/platforms/{platform}` replaces the saved details | A key was rotated or a value was wrong |
| **Disable** (optional message first) | `PUT /api/platforms/{platform}/status` `enabled=false` | The platform is down. **Connect** is greyed out for people and shows the message. Connected accounts stay |
| **Enable** | same call, `enabled=true` | Turns it back on and clears the message |
| **Delete** (after confirming) | `DELETE /api/platforms/{platform}` removes the saved details | Unregisters the platform. Refused with `409` while accounts are still connected: disconnect them first |

## 3. Connect apps: connect an account
**Click:** **Connect apps** > **Connect <platform>**.
A platform that is not registered shows **Set up in Admin** instead. A disabled one shows its message and cannot be clicked.

**Backend, step by step:**
1. `POST /api/platforms/{platform}/connect` reads the saved details, creates a one-time `state` (saved in `oauth_state`, valid 10 minutes), sets a cookie, and returns the platform's sign-in address.
2. The browser goes to the platform's own sign-in page. You sign in and allow the permissions there. We never see your password.
3. The platform sends the browser back to the callback URL with a `code`.
4. `GET /callback/{platform}` checks `state` and the cookie, exchanges the `code` for a token, reads the account (channel, profile or Instagram account) and the permissions granted, and saves one row in `account` with the token encrypted.
5. The browser returns to the UI with a banner: "<Platform> connected", or the reason it failed.

**Why:** the stored token is what later lets the app publish on that account.

| Banner | Meaning |
|---|---|
| Sign-in was cancelled | You pressed cancel at the platform |
| The sign-in expired or was already used | `state` or cookie missing, wrong or older than 10 minutes. Try again |
| A required permission was not granted | Connect again and allow everything asked |
| The platform rejected the sign-in | The platform refused the code, or the sign-in returned no account |
| This platform is currently down | The platform is disabled in Admin |

Signing in with the same account again updates its row; it does not add a second one.

## 4. Connect apps: connected accounts
The list shows each account with its name, username, status and "access until" date when the token expires.

| Status | Meaning |
|---|---|
| Connected | Token is valid |
| Expired | Token has run out. Click **Connect** again for that platform |

**Click:** **Disconnect** > confirm.
**Backend:** `DELETE /api/accounts/{id}` deletes the account row, which holds the stored token and details. Nothing is kept as inactive.
**Why:** the app stops being able to post for that account. It does not withdraw access at the platform: remove the app in that platform's settings for connected apps to do that.

## 5. Theme
The selector in the header sets **System**, **Light** or **Dark**. It is saved in the browser only; nothing goes to the backend.

## 6. New design (for review)
**Status: design, for review. No code until the owner approves.**

**Look.** The screens follow the template the owner shared as a picture: Creative Tim's *Material Dashboard* (Bootstrap 4). That means a left sidebar with the active item in a purple pill, a light header with search and round icon buttons, stat cards whose coloured icon tile stands out of the card, colour-headed chart cards (green, orange, red) with a small footer line, and purple and orange card headers with tabs. Only the picture has been shared, not the files; the exact package (the Bootstrap 4 theme or its React edition) is decided when the files arrive, and its licence is checked first, because this repository is public (MIT). The colours and layout come from the template. **The icons do not: wherever a platform appears, its real logo is shown**, full colour and unchanged, as the platform's brand rules ask.

**Navigation (sidebar).** Dashboard, Upload, Uploads, Accounts, Admin. The theme selector (System, Light, Dark) stays in the header.

### Dashboard
| Shows | Backend | Why |
|---|---|---|
| Four stat cards: connected accounts, uploads in progress, published, failed | `GET /api/accounts`; `GET /api/accounts/{id}/uploads?status=...&size=1`, using `total` | Where things stand at a glance |
| One card per platform with its logo, its connected accounts and a **Connect** or **Upload** button | `GET /api/platforms/supported`, `GET /api/accounts` | Start from the platform |
| Recent uploads: platform logo, type, status badge, time | `GET /api/accounts/{id}/uploads?size=10` for each account | See what is running; refreshes every 5 seconds while something is unfinished |

Charts by day come later: the uploads list has no date filter yet, and the UI adds no API of its own.

### Upload
| Click | Backend | Why |
|---|---|---|
| Choose the **account** (its platform logo and name) | `GET /api/accounts` | Every upload belongs to one account |
| Choose the **post type** (tabs: for Instagram Reel, Image, Story, Carousel; for LinkedIn Text, Images, Video, Document, Article, Poll, Reshare; for YouTube Video) | none | Each type has its own fields |
| Fill in the form: the required fields first, the optional ones under **More**, file links with a preview, and a box **Extra fields (JSON)** that is merged into the body | none | The API takes the platform's own fields, so any option works without a UI change |
| **Upload** | `POST /api/accounts/{id}/<platform>/<type>` | Returns `202` with the `upload_id`; a message links to the upload |

The form shows the platform's own limits as hints (for example the caption length). Errors from `400` are shown on the field they name.

### Uploads
A table with the platform logo, type, status badge, `post_id` link and time, filters for status, platform and type, and paging (`GET /api/accounts/{id}/uploads`).

| Click | Backend | Why |
|---|---|---|
| A row | `GET /api/accounts/{id}/uploads/{upload_id}` | A side panel shows the steps `ACCEPTED`, `PROCESSING`, `PUBLISHING`, `PUBLISHED` as a line, the link to the post, `post_id` with a copy button, and for `FAILED` the error: who failed, the message, the platform's own error |

An upload that is `PUBLISHED` with no `post_id` says "Published. Find the post in the list."

### Posts, per account
In **Accounts**, each account has a **Posts** tab, by what the platform allows ([API](../api.md#platform-operations)):

| Platform | Shows | Actions |
|---|---|---|
| Instagram | The account's posts (caption, type, thumbnail, link), paged | Open |
| YouTube | The channel's videos, paged | Open, **Edit** (title, description, tags, privacy; the form first reads the video so nothing is lost), **Delete** (confirm: permanent) |
| LinkedIn | No list (LinkedIn does not allow it). A box to paste a post URN | **Edit text**, **Delete** (confirm) |

### Accounts and Admin
The same as sections 2 to 4, in the new look, with each platform's real logo. Disconnect shows `409` as "An upload is still running for this account".
