# Architecture (high level design)

## Context
```mermaid
flowchart LR
  U[You] -->|Swagger / REST| A[social-publisher]
  A --> P[(Postgres: publisher)]
  A --> Y[YouTube Data API]
  A --> L[LinkedIn API]
  A --> I[Instagram API]
  A --> S[(R2 / S3 staging)]
  I -. downloads media .-> S
  B[Lambda redirect] -. HTTPS callback .-> A
```

## Containers
| Part | Technology | Where |
|------|------------|-------|
| API | Java 25, Spring Boot 4.2 | Docker, `127.0.0.1:8080` |
| Database | Postgres 17 (`local-postgres`) | Existing `local-ai-stack` network |
| Media staging | Cloudflare R2 or S3 | Instagram file uploads only |
| OAuth redirect | AWS Lambda Function URL | Optional, when HTTPS is required |

The Lambda arrow is a browser redirect: the Lambda never connects to your machine.

## Modules
| Package | Responsibility |
|---------|----------------|
| `web` | Controllers and error mapping |
| `account` | Login flow, token storage and refresh |
| `post` | Validation, background publishing, status |
| `platform` | One adapter per platform |
| `media` | Temporary public links |
| `config` | Properties, encryption, API key, OpenAPI |

## Quality attributes
- **Extensibility:** the services depend on `PlatformAdapter` only.
- **Safety:** unfinished posts become `UNKNOWN` after a restart and are never re-sent.
- **Limits:** one instance only; background work is in memory.
