# social-publisher

Spring Boot 4.2 / Java 25 service that publishes to social platforms. Read `docs/design/LLD.md` before changing flows.

## Commands
- Test: `./gradlew test` (needs Docker)
- Run: `docker compose up -d --build`
- Docs to HTML: see the `docs-to-html` skill

## Rules
- Never log or return tokens. Request URLs can contain them.
- Never retry a publish automatically.
- Always send YouTube `privacyStatus`; a missing value means public.
- Do not publish to a real account without the user's explicit go-ahead.
- Boot 4 uses Jackson 3 (`tools.jackson`).
