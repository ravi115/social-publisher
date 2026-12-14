---
name: release-check
description: Checks before committing or releasing social-publisher.
---
1. `./gradlew test` passes.
2. `git status` shows no `.env` or token files.
3. Docs and CHANGELOG match the change; rebuild HTML with `docs-to-html`.
