---
name: run-local
description: Build, run and smoke-test social-publisher locally in Docker.
---
1. Check `local-postgres` is up and `.env` exists (never print its values).
2. `docker compose up -d --build`
3. `curl -s localhost:8080/actuator/health` must show UP.
4. Open `http://localhost:8080/swagger-ui.html`; `/api/**` without a key must give 401.
