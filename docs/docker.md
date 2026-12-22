# Docker

Two images: the API (`tomcat:11.0-jre25-temurin`) and the UI (Caddy, which serves HTTPS and passes `/social-publisher/*` to the API).

Ready-made images: `ravi115ranjan/social-publisher` and `ravi115ranjan/social-publisher-ui` on Docker Hub; the run steps are in [dockerhub](dockerhub.md). To build them yourself:

```bash
(cd social-publisher && gradle build && docker build -t social-publisher .)
docker build -t social-publisher-ui social-publisher-ui
docker network create social-publisher

docker run -d --name social-publisher --network social-publisher --label com.docker.compose.project=social-publisher -p 127.0.0.1:8080:8080 -v social-publisher-data:/data \
  -e APP_API_KEY=... -e APP_ENCRYPTION_KEY=... -e OAUTH_REDIRECT_BASE=https://localhost/social-publisher social-publisher

docker run -d --name social-publisher-ui --network social-publisher --label com.docker.compose.project=social-publisher -p 127.0.0.1:80:80 -p 127.0.0.1:443:443 \
  -v social-publisher-caddy:/data -e SITE_ADDRESS=https://localhost social-publisher-ui
```

**Groups.** Docker Desktop groups containers by the label `com.docker.compose.project`. Our services are in the group `social-publisher` (the label above). Shared resources (PostgreSQL, MySQL, LocalStack, Redis) are in the group `local-ai-stack`, which is not ours to change except to add the test resources ([test](test.md#where-the-containers-run)). A label can only be set when a container is created.

UI: `https://localhost/`. Swagger UI: `http://localhost:8080/social-publisher/swagger-ui.html`. Health: `/social-publisher/actuator/health`.

For `localhost`, Caddy makes its own certificate, so the browser warns once. For a real domain it gets a public one: set `SITE_ADDRESS` and `OAUTH_REDIRECT_BASE` to the domain and publish ports 80 and 443 to the internet.

| Variable | Required | Purpose |
|---|---|---|
| `APP_API_KEY` | yes | Protects `/api/**` |
| `APP_ENCRYPTION_KEY` | yes | [Encryption](security.md) |
| `OAUTH_REDIRECT_BASE` | yes | HTTPS address the platforms send users back to |
| `SPRING_PROFILES_ACTIVE` | no | `prod` (default) or `qa`; see [environments](test.md#environments). Production never uses `qa` |
| `APP_UI_URL` | no | Where the browser goes after sign-in; default: the root of that address |
| `DB_URL`, `DB_USER`, `DB_PASSWORD` | no | External database; default is H2 in `/data` |
| `SITE_ADDRESS` (UI) | no | Address the UI serves; default `https://localhost` |
| `API_UPSTREAM` (UI) | no | Where the API is; default `social-publisher:8080` |

## Callback URLs
Register in each platform's developer portal, exactly (for local use):

```text
https://localhost/social-publisher/callback/youtube
https://localhost/social-publisher/callback/linkedin
https://localhost/social-publisher/callback/instagram
```

For public use replace `localhost` with your domain. The domain must point to the machine, with ports 80 and 443 forwarded to it.
