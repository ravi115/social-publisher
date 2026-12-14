# Database

Requirement: built-in H2, portable to other relational databases, schema created and updated at startup.

JPA/Hibernate with `ddl-auto=update`; no Flyway and no SQL scripts.

| Database | How | Tested |
|----------|-----|--------|
| H2 (default) | File in `/data` | Yes |
| PostgreSQL | `DB_URL=jdbc:postgresql://host:5432/publisher` | Yes |
| MySQL | `DB_URL=jdbc:mysql://host:3306/publisher` | Yes (8.4) |

Other databases need their JDBC driver added and are untested. The database and user must exist; tables are created at startup.

## Schema

Taken from the statements Hibernate runs on H2 at first start. PostgreSQL and MySQL use their own type names for the same columns (`uuid`, `clob`, `timestamp`).

```mermaid
erDiagram
    account ||..o{ post : "account_id (no foreign key)"
    account {
        uuid id PK
        varchar platform
        varchar external_id
    }
    post {
        uuid id PK
        uuid account_id "not enforced"
        varchar idempotency_key UK
    }
    oauth_state {
        varchar state PK
    }
```

### account
One connected platform account.

| Column | Type | Null | Notes |
|--------|------|------|-------|
| `id` | uuid | no | Primary key |
| `platform` | varchar(32) | no | `YOUTUBE`, `LINKEDIN`, `INSTAGRAM` |
| `external_id` | varchar(255) | no | The platform's id for the account |
| `display_name` | varchar(255) | no | |
| `access_token_enc` | clob | no | Encrypted (AES-256-GCM) |
| `refresh_token_enc` | clob | yes | Encrypted |
| `expires_at` | timestamp with time zone | yes | Access token expiry |
| `updated_at` | timestamp with time zone | no | |

Unique: (`platform`, `external_id`), so reconnecting an account updates its row.

### post
One publish request and its result.

| Column | Type | Null | Notes |
|--------|------|------|-------|
| `id` | uuid | no | Primary key |
| `account_id` | uuid | no | Holds `account.id`; no foreign key |
| `idempotency_key` | varchar(255) | yes | Unique |
| `status` | varchar(32) | no | `PUBLISHING`, `PUBLISHED`, `FAILED`, `UNKNOWN` |
| `title` | clob | yes | |
| `caption` | clob | yes | |
| `external_id` | varchar(255) | yes | The platform's id for the published post |
| `error` | clob | yes | Failure reason |
| `created_at` | timestamp with time zone | no | |
| `updated_at` | timestamp with time zone | no | |

### oauth_state
One-time value that ties a platform's login callback to a login this app started. Related to no other table.

| Column | Type | Null | Notes |
|--------|------|------|-------|
| `state` | varchar(64) | no | Primary key |
| `platform` | varchar(32) | no | |
| `expires_at` | timestamp with time zone | no | 10 minutes after login starts |

## Keys, joins and indexes
- Primary keys: one per table, as above.
- Foreign keys: **none**. The entities hold `account_id` as a plain value, not a JPA relationship.
- Joins: **none**. Every query reads or changes a single table.
- Deleting an account: the app deletes its posts, then the account, as two separate steps. The database does not guard this, so a failure between them, or a publish request arriving at the same moment, can leave the two tables inconsistent.
- Indexes: only those behind the primary keys and the two unique constraints.

## Rules for changes
- Add only: new columns are nullable or have a default. `update` does not rename, drop or move data.
- Store enums as strings in entities, so a new platform needs no schema change.
- No database-specific column types or native queries.
- If data ever has to be moved, introduce Flyway then, starting from a baseline.
