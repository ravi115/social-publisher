# social-publisher
Gradle multi-module Spring Boot 4.2 / Java 25. Read `docs/architecture.md` and agree design changes with the user before coding.

## Commands
- The Gradle project is `social-publisher/`; run Gradle and Docker commands there.
- Build and test: `gradle build` (needs Docker; there is no wrapper). Produces the WAR.
- Image (after the build): `docker build -t social-publisher:local .`

## Rules
- `rest` and `mcp` depend on `api`, never `impl`.
- Base package `com.socialpublisher.cloud`; database changes are add-only (`docs/database.md`).
- Versions in `gradle.properties`, dependencies in `dependencies.gradle`.
- Keep `social-publisher.yaml` in step with the controllers.
- Never log or return tokens. Never retry a publish automatically.
- Always send YouTube `privacyStatus`.
- Do not publish to a real account or push an image without the user's go-ahead.
