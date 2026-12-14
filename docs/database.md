# Database

Requirement: built-in H2, portable to other relational databases, schema created and updated at startup.

JPA/Hibernate with `ddl-auto=update`; no Flyway and no SQL scripts.

| Database | How | Tested |
|----------|-----|--------|
| H2 (default) | File in `/data` | Yes |
| PostgreSQL | `DB_URL=jdbc:postgresql://host:5432/publisher` | Yes |
| MySQL | `DB_URL=jdbc:mysql://host:3306/publisher` | Yes (8.4) |

Other databases need their JDBC driver added and are untested. The database and user must exist; tables are created at startup.

## Tables
`account` (encrypted tokens), `post` (status and history), `oauth_state` (one-time login check).

## Rules for changes
- Add only: new columns are nullable or have a default. `update` does not rename, drop or move data.
- Store enums as strings in entities, so a new platform needs no schema change.
- No database-specific column types or native queries.
- If data ever has to be moved, introduce Flyway then, starting from a baseline.
