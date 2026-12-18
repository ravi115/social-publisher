# Instagram sign-in: proposed change

Status: **for review**. Nothing here is built.

## Goal
A person clicks **Connect**, signs in with Facebook, picks their Page and Instagram account, and is done. No business portfolio or ad account questions.

## Why it changes
The login configuration in use today asks Meta for a **system-user** token. Meta therefore asks the person for business assets, and the sign-in was cancelled there.

The new design asks for an ordinary **user** token.

| | Today | Proposed |
|---|---|---|
| Token type | System user | User |
| Person picks | Business portfolio and assets | Facebook Page and Instagram account |
| Accounts are read from | `/me/assigned_instagram_accounts` | `/me/accounts` (the person's Pages) |
| Token life | Does not expire | About 60 days |
| Facebook Page needed | No | **Yes** |

## What the person needs
- An Instagram **Business** or **Creator** account.
- A Facebook Page linked to it.
- A role on the Meta app, until Meta approves it (App Review and Business Verification).

## Flow
```mermaid
sequenceDiagram
  actor U as Person
  participant A as social-publisher
  participant F as Facebook
  participant G as Graph API
  U->>A: Connect Instagram
  A->>U: Redirect to the Facebook sign-in (config_id, state)
  U->>F: Sign in, choose Page and Instagram account
  F->>A: /callback/instagram with code
  A->>G: Exchange code for a user token
  A->>G: Exchange it for a long-lived token
  A->>G: Read granted permissions (debug_token)
  A->>G: List Pages and their Instagram accounts
  A->>A: Save one row per Instagram account
  A->>U: Back to the page: connected
```

## Meta console (settings only)
1. In Facebook Login for Business, create a configuration with **User access token**.
2. Give it only: `instagram_basic`, `instagram_content_publish`, `pages_show_list`, `pages_read_engagement`.
3. Add `https://localhost/social-publisher/callback/instagram` to **Valid OAuth Redirect URIs** (Facebook Login for Business > Settings). Only the `foremo.duckdns.org` address is listed today.
4. Put the new configuration's ID in `config_id` (Admin screen).

## Code changes
Only the Instagram client. The API, database tables, `app_config` keys and UI stay the same.

| Step | Call | Change |
|---|---|---|
| Sign-in page | `GET /dialog/oauth` | None |
| Code to token | `POST /{version}/oauth/access_token` | None |
| Long-lived token | `POST /{version}/oauth/access_token` with `grant_type=fb_exchange_token`, `client_id`, `client_secret`, `fb_exchange_token` | New |
| Permissions | `GET /{version}/debug_token` | Require all four |
| Accounts | `GET /{version}/me/accounts?fields=instagram_business_account{id,username,name,profile_picture_url}` | Replaces the current call; read every result page; skip Pages with no Instagram account |

| Result | Behaviour (as today) |
|---|---|
| Person cancels | `?error=cancelled` |
| A permission is refused | `?error=permissions` |
| No Page has an Instagram account | `?error=platform` |

## Documents to update on approval
[database](database.md) (Instagram config and account source), [LLD](lld.md) (permissions and calls), [test](test.md) (mock and cases).

## Tests
- Unit: long-lived exchange; account list with several result pages and a Page without Instagram.
- API (mock): connect two accounts; missing permission; no Instagram account.

## Open points, checked only by trying
- ~~Whether the existing Meta app offers the **User access token** configuration.~~ Checked: it does (Create configuration > Access token).
- Whether a Page managed through a business portfolio also needs `ads_read` or `business_management`.

## Not in this change
Renewing the token before it expires, and publishing.
