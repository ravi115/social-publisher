# API
Base URL: `http://localhost:8080/social-publisher`

- Swagger UI: `/social-publisher/swagger-ui.html`
- Contract: `rest-base/src/main/resources/social-publisher.yaml`, served at `/social-publisher/social-publisher.yaml`. It is maintained by hand: change it with the controllers.

| Method | Path (after the base URL) | Purpose |
|--------|---------------------------|---------|
| GET | `/connect/{platform}` | Start login, in the browser |
| GET | `/callback/{platform}` | Login return |
| GET | `/api/accounts` | List accounts |
| DELETE | `/api/accounts/{id}` | Disconnect |
| POST | `/api/posts` | Publish (multipart) |
| GET | `/api/posts`, `/api/posts/{id}` | Status and history |

`/api/**` needs the `X-API-Key` header. Platforms: `youtube`, `linkedin`, `instagram`.

`POST /api/posts` takes `file` or `mediaUrl` (public HTTPS), for every platform.
