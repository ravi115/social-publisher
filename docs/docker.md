# Docker

Image base: `tomcat:11.0-jre25-temurin`. Run `gradle build`, then `docker build -t social-publisher .` in `social-publisher/`.

```bash
docker run -p 8080:8080 -v social-publisher-data:/data \
  -e APP_API_KEY=... -e APP_ENCRYPTION_KEY=... social-publisher
```

Swagger UI: `http://localhost:8080/social-publisher/swagger-ui.html`. Health: `/social-publisher/actuator/health`.

| Variable | Required | Purpose |
|---|---|---|
| `APP_API_KEY` | yes | Protects `/api/**` |
| `APP_ENCRYPTION_KEY` | yes | [Encryption](security.md) |
| `DB_URL`, `DB_USER`, `DB_PASSWORD` | no | External database; default is H2 in `/data` |

## Callback URL (needed once sign-in is built)
At startup the app will take one more variable:

| Variable | Value |
|---|---|
| `OAUTH_REDIRECT_BASE` | `https://<your domain>/social-publisher` |

The app derives one callback URL per platform from it. Register each in that platform's developer portal, exactly:

```text
https://<your domain>/social-publisher/callback/youtube
https://<your domain>/social-publisher/callback/linkedin
https://<your domain>/social-publisher/callback/instagram
```

It must be HTTPS, ended by a reverse proxy or load balancer in front of the container. The domain is not chosen yet.
