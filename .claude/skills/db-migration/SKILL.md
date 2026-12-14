---
name: db-migration
description: Change the social-publisher database schema with Flyway.
---
Add `src/main/resources/db/migration/V<n>__<name>.sql`. Never edit an applied migration. Update repositories and the ER diagram in `docs/design/LLD.md`, then run `./gradlew test`.
