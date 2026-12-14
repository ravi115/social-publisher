---
name: add-platform-adapter
description: Add support for a new social platform (TikTok, X, Threads...) to social-publisher.
---
1. Read the platform's current official API docs for OAuth and publishing; do not rely on memory.
2. Add the value to `platform/Platform.java`.
3. Implement `PlatformAdapter` as a `@Component` in `platform/`.
4. Add its client config to `AppProperties`, `application.yml`, `.env.example`.
5. Add the callback path to `aws/oauth-redirect/index.mjs`.
6. Test request building with `MockRestServiceServer`.
7. Update the PRD table, LLD class diagram and RUNBOOK.
