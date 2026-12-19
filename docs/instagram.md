# Instagram sign-in

Status: **built and verified** (pipzo.ai connected on 2026-12-19).

## Design
Facebook Login for Business, **Unified login**. A person clicks **Connect** and Meta's own dialog lets them pick a business portfolio and an Instagram account. No Facebook Page is needed, and nothing is set up per person.

Meta's older "Instagram Login" is not offered to new apps, and a Page-based login needs an Instagram account linked to a Page.

| | |
|---|---|
| Sign-in page | `GET /dialog/oauth` with `client_id`, `config_id`, `redirect_uri`, `state` |
| Code to token | `POST /{version}/oauth/access_token` |
| Permissions | `GET /{version}/debug_token`: `instagram_basic` and `instagram_content_publish` required |
| Accounts | `GET /{version}/me/assigned_instagram_accounts`: one row per account |

## Flow
```mermaid
sequenceDiagram
  actor U as Person
  participant A as social-publisher
  participant F as Meta dialog
  participant G as Graph API
  U->>A: Connect Instagram
  A->>U: Redirect to the Meta dialog (config_id, state)
  U->>F: Sign in with Facebook or Instagram, pick portfolio and account
  F->>A: /callback/instagram with code
  A->>G: Exchange code for a token
  A->>G: Read granted permissions
  A->>G: List the assigned Instagram accounts
  A->>A: Save one row per account
  A->>U: Back to the page: connected
```

## Meta console (settings, done)
1. Facebook Login for Business: use the **Instagram API (Unified Login)** configuration; permissions `instagram_basic`, `instagram_content_publish`.
2. Add the callback URL to **Valid OAuth Redirect URIs**.
3. In the Admin screen: `client_id` (Meta App ID), `client_secret`, `config_id`, `api_version`.

## What the person needs
- An Instagram **professional** account in a business portfolio. Signing in with the Instagram identity that owns the account selects it directly.
- A role on the Meta app, until Meta approves it for everyone (App Review and Business Verification).

## Result handling
| Result | Behaviour |
|---|---|
| Person cancels | `?error=cancelled` |
| A permission is refused | `?error=permissions` |
| No account assigned | `?error=platform` |

## Not in this change
Renewing tokens, publishing, Meta App Review.
