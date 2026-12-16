# social-publisher
Publishes to YouTube, LinkedIn and Instagram. Gradle multi-module Spring Boot 4.2 / Java 25, deployed as a WAR on Tomcat. Requirements: `docs/prd.md`.

## Design rules (mandatory)
- Uniform and generic: every platform follows the same configuration, login flow and redirect URL pattern. No platform gets its own workaround.
- One redirect base for all platforms: `<public URL of the app>/callback/{platform}`.
- Production design only. Do not propose or build shortcuts; if something cannot meet this, say so and agree the design first.

## Working agreement
- Review design with the owner before coding: give pros, cons and what could be better.
- After a verified change, commit and push.
- Keep `docs/` current: record each new requirement in the matching file.
- Check `knowledgebase/curl/` (platform API reference with curl) before designing or changing a platform adapter; update it when an API differs from it.

## Layout
- The Gradle project is `social-publisher/`, with its modules inside it. Run Gradle and Docker there.
- Base package `com.socialpublisher.cloud` (`.api`, `.impl`, `.rest`, `.mcp`). `rest` and `mcp` never depend on `impl`.
- Context path `/social-publisher` on every endpoint.

## Commands
- `gradle build` (needs Docker for tests; no Gradle wrapper) produces `build/libs/social-publisher-<buildNo>.war`
- `docker build -t social-publisher:local .` packages that WAR

## Rules
- Do not add back: `.env.example`, `CONTRIBUTING.md`, a Compose-based install, the Gradle wrapper, `scripts/`, `design-system/`, `aws/`.
- Database changes are add-only, no Flyway (`docs/database.md`).
- Keep `social-publisher.yaml` in step with the controllers.
- Never log or return tokens. Never retry a publish automatically. Always send YouTube `privacyStatus`.
- Docker Hub credentials are shell variables `docker_username` and `docker_password`; never commit them.
- Do not publish to a real account or push an image without the owner's go-ahead.
