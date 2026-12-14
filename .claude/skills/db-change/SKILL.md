---
name: db-change
description: Change the social-publisher database model (JPA entities).
---
Edit the entity in `impl`, following the rules in `docs/database.md` (add-only, strings for enums, no native SQL). Then run `gradle build`, which tests H2, PostgreSQL and MySQL.
