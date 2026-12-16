---
name: run-local
description: Build, run and smoke-test social-publisher locally in Docker.
---
1. Build and run both containers as in `docs/docker.md`; never print secret values.
2. `/social-publisher/actuator/health` shows UP, `/social-publisher/swagger-ui.html` loads and `https://localhost/` shows the UI.
3. API tests: `social-publisher/api-test/run.sh h2|postgres|mysql`.
