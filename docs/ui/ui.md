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
The list shows each account with its name, username and status. The platform sign-in has its own life, so the date is worded for what it means, never as "access until":
- Sign-in renews itself (YouTube): no date.
- More than 7 days left: "Reconnect by 12 Feb 2027 to keep publishing" in grey.
- 7 days or fewer: the same line in amber, with a Reconnect button.
- Passed: "Sign-in expired. Reconnect to publish." in red, with a Reconnect button; uploads for the account are refused until then.

| Status | Meaning |
|---|---|
| Connected | Token is valid |
| Expired | Token has run out. Click **Connect** again for that platform |

**Click:** **Disconnect** > confirm.
**Backend:** `DELETE /api/accounts/{id}` deletes the account row, which holds the stored token and details. Nothing is kept as inactive.
**Why:** the app stops being able to post for that account. It does not withdraw access at the platform: remove the app in that platform's settings for connected apps to do that.

## 5. Theme
One icon button in the header (monitor, sun or moon) shows the current choice and cycles **System**, **Light**, **Dark** when pressed; it has no text. It is saved in the browser only; nothing goes to the backend.

## 6. New design (for review)
**Status: design, for review. No code until the owner approves.**

**Look.** The screens follow the template the owner shared as a picture: Creative Tim's *Material Dashboard* (Bootstrap 4). That means a left sidebar with the active item in a purple pill, a light header with search and round icon buttons, stat cards whose coloured icon tile stands out of the card, colour-headed chart cards (green, orange, red) with a small footer line, and purple and orange card headers with tabs. Only the picture has been shared, not the files; the exact package (the Bootstrap 4 theme or its React edition) is decided when the files arrive, and its licence is checked first, because this repository is public (MIT). The colours and layout come from the template. **The icons do not: wherever a platform appears, its real logo is shown**, full colour and unchanged, as the platform's brand rules ask.

**Navigation (sidebar).** Home, Upload, Uploads, Accounts, Admin, Developers. The theme icon button stays in the header.

### Buttons and colour rules
- **Every button is coloured**, in both themes. None is plain text or a bare link: an action is a button (for example **All uploads**, **Track it**).
- Colour says the kind of action: **purple** is the main action of a view (Upload); **cyan** and **green** are ordinary actions; **red** is destructive (disconnect, delete); **orange** is a small secondary action inside text or a banner.
- **Neighbouring buttons never share a colour.** The ordinary buttons in a group alternate cyan and green, so a purple Upload, a green Posts and a cyan All uploads sit side by side.
- A choice of view inside a card header (platform tabs, post-type tabs) is a tab, not a button: it is translucent on the header and the selected one is lit.
- A filter with a handful of fixed values that is used often is a tab (platform); one with many values is a dropdown (account, status, type).
- An icon must not suggest activity that is not there: the **Ongoing** heading uses a static icon, never a spinner. Only a real running step pulses.
- Sign-in notes follow the expiry wording rule in [section 4](#4-connect-apps-connected-accounts).

### Home (after the API key)
The first screen is organised **per connection**: one card for each connected account, so you see at once what each one is doing.

| Shows | Backend | Why |
|---|---|---|
| A bar of totals: connected accounts, in progress, published, failed | `GET /api/accounts`; `GET /api/accounts/{id}/uploads?status=...&size=1`, using `total` | Where things stand at a glance |
| One **card per account**: the platform's real logo, the account's name, a status badge (Connected, Expired) | `GET /api/accounts` | Start from the connection |
| In the card, **Ongoing**: each unfinished upload with its type, its steps drawn as a line (`ACCEPTED`, `PROCESSING`, `PUBLISHING`) and the time | `GET /api/accounts/{id}/uploads?status=ACCEPTED`, `PROCESSING`, `PUBLISHING` | See what is running; refreshes every 5 seconds while something is unfinished |
| In the card, **Published**: the latest posts, each with a link that opens the post on the platform, and a thumbnail where there is one | `GET /api/accounts/{id}/uploads?status=PUBLISHED&size=5` (`permalink`) | Go straight to the post |
| In the card, **Failed**: the latest, with the reason in one line | `GET /api/accounts/{id}/uploads?status=FAILED&size=5` | Know what needs a second try |
| **Upload**, **Posts** and **All uploads** buttons on the card | none | Quick start for that account; All uploads opens the Uploads page for this account |

**Thumbnails.** The uploads list holds no picture, so a thumbnail is read from the platform's own list and matched by `post_id`. It is read when the card comes into view and kept in the browser for 5 minutes, not on every refresh, to spare the platform's limits:

| Platform | Thumbnail from | Notes |
|---|---|---|
| Instagram | `GET /api/accounts/{id}/instagram/posts`: `thumbnail_url` (video), `media_url` (image) | The links expire, so they are always read fresh |
| YouTube | `GET /api/accounts/{id}/youtube/videos`: `snippet.thumbnails` | 1 quota unit per page |
| LinkedIn | None: LinkedIn has no list for us | The platform's logo tile is shown |

A post with no thumbnail, or one published without a `post_id`, shows the logo tile and still has its link when there is one. Charts by day come later: the uploads list has no date filter yet, and the UI adds no API of its own.

### Upload
| Click | Backend | Why |
|---|---|---|
| Choose the **account** (its platform logo and name) | `GET /api/accounts` | Every upload belongs to one account |
| Choose the **post type** (tabs: for Instagram Reel, Image, Story, Carousel; for LinkedIn Text, Images, Video, Document, Article, Poll, Reshare; for YouTube Video) | none | Each type has its own fields |
| Fill in the form: the required fields first, the optional ones under **More**, file links with a preview, and a box **Extra fields (JSON)** that is merged into the body | none | The API takes the platform's own fields, so any option works without a UI change |
| **Upload** | `POST /api/accounts/{id}/<platform>/<type>` | Returns `202` with the `upload_id`; a message links to the upload |

The form shows the platform's own limits as hints (for example the caption length). Errors from `400` are shown on the field they name.

### Uploads
**Platform tabs** at the top of the card: All, YouTube, Instagram, LinkedIn. A tab shows only that platform, and the Account list then holds only that platform's accounts. Below them a table with the platform logo, type, status badge, `post_id` link and time, dropdown filters for account, status and type, and paging (`GET /api/accounts/{id}/uploads`).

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

### Admin: onboard a platform
Opening **Admin** with a platform not yet registered shows **Set up your platforms** first, one checklist per platform. Each step has the real link (the platform's developer portal, from the [knowledgebase](../../knowledgebase/curl/)) and a live tick where the app can know:

| Step | Tick |
|---|---|
| 1. Create the developer app in the platform's portal (link) | by hand |
| 2. Switch on the products and permissions it needs (listed) | by hand |
| 3. Add our **Callback URL** in the portal (shown, with a copy button) | by hand |
| 4. Paste the credentials here and **Register** | automatic: registered |
| 5. **Enable** the platform | automatic: enabled |
| 6. **Connect** an account to test it | automatic: an account exists |

Once a platform is done its checklist folds into the card described in section 2.

### Developers (the API guide)
A page for people who will call the API from code, written like a short product guide, not a reference. It does not show every call: **Swagger is the reference**, and the page links into it.

| Part | Holds |
|---|---|
| Quick start | Four steps with copy buttons, using this installation's address: send the key, connect an account, make the first upload, read its status |
| Examples | One call each for a reel, a video, a text post, and the status call, as `curl` with a `<your key>` placeholder (the real key is never printed) |
| How uploads work | The `202` and `upload_id`, the five statuses, what a failure and a retry mean; links to [api.md](../api.md#uploads) |
| Swagger | **Open Swagger UI** (`/social-publisher/swagger-ui.html`); one link per tag (Upload, Instagram, YouTube, LinkedIn, ...) that opens Swagger on that group; a link to the spec file `/social-publisher.yaml` |
