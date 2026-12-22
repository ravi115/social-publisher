# social-publisher

Publish to YouTube, LinkedIn and Instagram through one REST API (and an MCP endpoint). Source and full docs: https://github.com/ravi115/social-publisher

## Run it

No database is needed: it starts with an embedded H2 database kept in `/data`.

```bash
docker network create social-publisher

docker run -d --name social-publisher --network social-publisher -p 127.0.0.1:8080:8080 -v social-publisher-data:/data \
  -e APP_API_KEY=$(openssl rand -hex 32) -e APP_ENCRYPTION_KEY=$(openssl rand -base64 32) \
  -e OAUTH_REDIRECT_BASE=https://localhost/social-publisher ravi115ranjan/social-publisher

docker run -d --name social-publisher-ui --network social-publisher -p 127.0.0.1:80:80 -p 127.0.0.1:443:443 \
  -v social-publisher-caddy:/data -e SITE_ADDRESS=https://localhost ravi115ranjan/social-publisher-ui
```

Keep the two keys: the encryption key cannot be recovered, and without it the stored platform tokens cannot be read. Open `https://localhost/` (UI) or `http://localhost:8080/social-publisher/swagger-ui.html` (API).

## Variables

| Variable | Required | Purpose |
|---|---|---|
| `APP_API_KEY` | yes | Clients send it as `X-API-Key` |
| `APP_ENCRYPTION_KEY` | yes | 32 bytes, base64; encrypts stored tokens |
| `OAUTH_REDIRECT_BASE` | yes | HTTPS address the platforms send users back to |
| `DB_URL`, `DB_USER`, `DB_PASSWORD` | no | PostgreSQL or MySQL (JDBC URL); default is H2 in `/data` |
| `APP_UI_URL` | no | Where the browser goes after sign-in |
| `SITE_ADDRESS` (UI image) | no | Address the UI serves; default `https://localhost` |
| `API_UPSTREAM` (UI image) | no | Where the API is; default `social-publisher:8080` |

Examples: `DB_URL=jdbc:postgresql://host:5432/publisher`, `DB_URL=jdbc:mysql://host:3306/publisher`.

## Images

- `ravi115ranjan/social-publisher`: the API (Tomcat 11, Java 25). Health: `/social-publisher/actuator/health`.
- `ravi115ranjan/social-publisher-ui`: the web UI (Caddy; HTTPS and proxy to the API).
- Tags: `latest` and the version, for example `0.1.0`.

## Connect a platform

Register your own app with each platform and set its callback to `<OAUTH_REDIRECT_BASE>/callback/youtube` (or `linkedin`, `instagram`); steps in [docs/docker.md](https://github.com/ravi115/social-publisher/blob/main/docs/docker.md).

MIT license.
