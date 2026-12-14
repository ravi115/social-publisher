# Test strategy

| Level | What | Tool |
|-------|------|------|
| Unit | Encryption, request building, validation | JUnit, MockRestServiceServer |
| Integration | Connect, publish, idempotency on real Postgres | Testcontainers |
| Manual | A private post on each real platform | Swagger UI |

Run: `./gradlew test` (Docker must be running).

**Not covered:** LinkedIn upload calls, Instagram publish flow and R2 staging have no automated tests, and nothing has run against a real platform.
