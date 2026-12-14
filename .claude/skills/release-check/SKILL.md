---
name: release-check
description: Checks before committing or releasing social-publisher.
---
1. `gradle build` passes in `social-publisher/`.
2. `git status` shows no `.env` or token files.
3. `docs/`, `social-publisher.yaml` and CHANGELOG match the change.
