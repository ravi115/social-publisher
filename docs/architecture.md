# Architecture

## What the platform does
social-publisher is one API for publishing to YouTube, LinkedIn and Instagram, using the operator's own developer apps and accounts. Its parts, in the order they are designed and built:

| Part | Does | State |
|---|---|---|
| Platform registration | Stores each platform's developer app details, encrypted | For review |
| Sign-in and accounts | Connects accounts and keeps their tokens, with a simple page | For review |
| Publishing | Creates, gets and deletes posts | Not designed |

```mermaid
flowchart LR
  U[Operator] -->|HTTPS| W[social-publisher-ui]
  W -->|REST, X-API-Key| S[social-publisher]
  U -.->|REST or Swagger| S
  S --> D[(Database)]
  S -->|sign-in, later publishing| P[YouTube, LinkedIn, Instagram]
```

## How it is put together
Multi-module Gradle project (Java 25, Spring Boot 4.2), a WAR on Tomcat. Class-level detail: [LLD](lld.md).

| Module | Holds | Package |
|---|---|---|
| root (`social-publisher/`) | The application and its configuration | `com.socialpublisher.cloud` |
| `rest-base` | `social-publisher.yaml` and the code generated from it | `com.socialpublisher.cloud.rest.base` |
| `rest` | Controllers and filters | `com.socialpublisher.cloud.rest` |
| `api` | Service interfaces and domain types | `com.socialpublisher.cloud.api` |
| `impl` | Services and database layer | `com.socialpublisher.cloud.impl` |
| `mcp` | MCP definition and implementation (later) | `com.socialpublisher.cloud.mcp` |
| `social-publisher-ui` (beside `social-publisher/`) | The UI: React and TypeScript, served by Caddy in its own container | none |
| `api-test` | [API tests](test.md) (Karate) against the running image; not part of the WAR | none |

`gradle build` produces `build/libs/social-publisher-<buildNo>.war`; `buildNo` is a UTC timestamp, or `-PbuildNo=42`.
