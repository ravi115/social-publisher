# Docker image

Part of the [product requirements](prd.md).

## Requirements
- Tomcat image (`tomcat:11.0-jre25-temurin`), running `social-publisher-<buildNo>.war` as the root application.
- The image only packages the WAR; Gradle builds it beforehand.
- One tag that runs on x86 and ARM.
- Works with `docker run` alone. Compose may be offered later as a convenience.

## Build
```bash
cd social-publisher                # the Gradle project
gradle build                       # build/libs/social-publisher-<buildNo>.war
docker build -t social-publisher:local .
```
`buildNo` is a UTC timestamp (`yyyyMMddHHmmss`); CI can pass `-PbuildNo=42`.

## Run
```bash
docker run -d --name social-publisher -p 127.0.0.1:8080:8080 -v social-publisher-data:/data \
  -e APP_API_KEY -e APP_ENCRYPTION_KEY \
  -e YOUTUBE_CLIENT_ID -e YOUTUBE_CLIENT_SECRET \
  social-publisher:local
```
Swagger UI: http://localhost:8080/swagger-ui.html

| Variable | Needed | Meaning |
|----------|--------|---------|
| `APP_API_KEY` | Yes | Value callers send as `X-API-Key` |
| `APP_ENCRYPTION_KEY` | Yes | `openssl rand -base64 32`. Losing it makes stored tokens unreadable |
| `YOUTUBE_`, `LINKEDIN_`, `INSTAGRAM_` + `CLIENT_ID`, `CLIENT_SECRET` | Per platform used | Developer app credentials |
| `OAUTH_REDIRECT_BASE` | If not `http://localhost:8080` | Address the platforms redirect to (see [architecture](architecture.md)) |
| `DB_URL`, `DB_USER`, `DB_PASSWORD` | No | External database instead of H2 |
| `S3_ENDPOINT`, `S3_BUCKET`, `S3_ACCESS_KEY`, `S3_SECRET_KEY`, `S3_REGION` | No | Staging for Instagram file uploads |

## Data
H2 lives in the `/data` volume. Without the volume, accounts are lost with the container.

## Publish to Docker Hub (not done yet)
The WAR is platform independent, so one command produces both architectures under one tag:
```bash
docker buildx build --platform linux/amd64,linux/arm64 -t <user>/social-publisher:<buildNo> --push .
```
The Docker Hub overview page should repeat the Run section above.

## Choices
- Tomcat's access log is off, because it would record OAuth login codes.
- The container runs as a non-root user and reports health at `/actuator/health`.
