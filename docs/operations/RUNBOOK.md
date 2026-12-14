# Runbook

## First run
1. `cp .env.example .env` and fill it in.
2. Create the role and database `publisher` in `local-postgres`.
3. `docker compose up -d --build`
4. Open `http://localhost:8080/swagger-ui.html`.

## Developer apps
| Platform | Needed | Redirect URI |
|----------|--------|--------------|
| YouTube | Google Cloud project, YouTube Data API v3, OAuth web client | `<base>/callback/youtube` |
| LinkedIn | Products "Sign In with LinkedIn using OpenID Connect" and "Share on LinkedIn" | `<base>/callback/linkedin` |
| Instagram | Meta app with Instagram Login, professional account added | `<base>/callback/instagram` (HTTPS, see `aws/oauth-redirect`) |

A Google consent screen in "Testing" issues refresh tokens that expire after 7 days.

## Troubleshooting
| Symptom | Action |
|---------|--------|
| 401 | Send `X-API-Key` |
| "not configured" | Set the client id and secret, then `docker compose up -d` |
| Post `FAILED` | Read `error` on `GET /api/posts/{id}` |
| Post `UNKNOWN` | Check the platform before resending |

Logs: `docker logs social-publisher`
