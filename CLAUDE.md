# social-publisher

Publishes to YouTube, LinkedIn and Instagram. Gradle multi-module Spring Boot 4.2 / Java 25, WAR on Tomcat.

## Working agreement
- Design one part, have the owner review it, then code it.
- Documents are short and hold only what was asked and reviewed.
- One uniform, production design; no per-platform workarounds.
- Commit and push after a verified change; keep `docs/` current.

## Layout and commands
`social-publisher/` holds the app and the modules `api`, `impl`, `rest`, `rest-base`, `mcp`.
`gradle build` in that folder (no wrapper). Docker: `docs/docker.md`.

## Rules
- Never log or return secrets or tokens.
- Check `knowledgebase/curl/` before designing anything for a platform.
- Do not add back `.env.example`, `CONTRIBUTING.md`, Compose-based install, Gradle wrapper, `scripts/`, `design-system/`, `aws/`.
- Never commit `docker_username` / `docker_password`; no image push or real publishing without the owner's go-ahead.
