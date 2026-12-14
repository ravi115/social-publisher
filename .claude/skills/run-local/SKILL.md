---
name: run-local
description: Build, run and smoke-test social-publisher locally in Docker.
---
1. In `social-publisher/`: `gradle build && docker build -t social-publisher:local .`
2. Run it as shown in `docs/docker.md`; never print secret values.
3. `/actuator/health` shows UP, `/swagger-ui.html` loads, `/api/accounts` without a key gives 401.
