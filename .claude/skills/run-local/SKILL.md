---
name: run-local
description: Build, run and smoke-test social-publisher locally in Docker.
---
1. In `social-publisher/`: `gradle build && docker build -t social-publisher:local .`
2. Run it as shown in `docs/docker.md` (`OAUTH_REDIRECT_BASE` is required and must be HTTPS); never print secret values.
3. `/social-publisher/actuator/health` shows UP, `/social-publisher/swagger-ui.html` loads, `/social-publisher/api/accounts` without a key gives 401.
