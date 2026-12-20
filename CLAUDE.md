# social-publisher

Publishes to YouTube, LinkedIn and Instagram. Gradle multi-module Spring Boot 4.2 / Java 25, WAR on Tomcat.

## Working agreement
- Design and build one part at a time (approval gate below).
- Documents are short and hold only what was asked and reviewed.
- Every explanation in a document is one precise line; if one line cannot be precise, two lines at most.
- One uniform, production design; no per-platform workarounds.
- Commit and push after a verified change; keep `docs/` current.

## Approval gate
1. Write or update the documents first: `docs/api.md`, `social-publisher.yaml`, `docs/database.md`, `docs/lld.md`, `docs/architecture.md`, `docs/test.md`.
2. Stop and let the owner review them.
3. Generate or write code **only after the owner says "approve"** for that part.

## Contract first
- Every endpoint in `docs/api.md` is also in `rest-base/src/main/resources/social-publisher.yaml`, and the two change together.
- API interfaces and models are generated from that file at compile time (`docs/lld.md`). Never edit or commit generated code, or hand-write a mapping the spec covers.
- Controllers in `rest` implement the generated interfaces and hold no logic. Service interfaces go in `api`; services and database code go in `impl`.
- If code has to differ from the documents, change the documents and ask for approval again.

## Layout and commands
`social-publisher/` holds the app and the modules `api`, `impl`, `rest`, `rest-base`, `mcp`, `api-test`. `social-publisher-ui/` (beside it) is the web UI.
`gradle build` in that folder (no wrapper). Docker: `docs/docker.md`.
- Two environments from one image, chosen by the profile (`prod` default, `qa`): every test runs in `qa` first, and the tested image is the one released (`docs/test.md`).
- Containers are grouped: resources (databases, LocalStack) in `local-ai-stack`, our services in `social-publisher`.
- Packages: by feature, then platform; no platform class in a generic package (`docs/lld.md#packages`).

## Rules
- Never log or return secrets or tokens.
- Check `knowledgebase/curl/` before designing anything for a platform.
- Do not add back `.env.example`, `CONTRIBUTING.md`, Compose-based install, Gradle wrapper, `scripts/`, `design-system/`, `aws/`.
- Never commit `docker_username` / `docker_password`; no image push or real publishing without the owner's go-ahead.
