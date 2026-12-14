# Architecture

## Repository layout
```
social-publisher/            repository root
├── .claude/  docs/  CLAUDE.md  CHANGELOG.md  README.md  LICENSE
└── social-publisher/        Gradle project and main application
    ├── src/                 main class, application.yml, end-to-end tests
    ├── api/  impl/  rest/  rest-base/  mcp/
    ├── settings.gradle  build.gradle  dependencies.gradle  gradle.properties
    └── Dockerfile
```

## Modules
```mermaid
flowchart TD
  app[social-publisher] --> impl
  app --> rest
  app --> mcp
  rest --> api
  rest --> rb[rest-base]
  impl --> api
  mcp --> api
```

| Module | Package | Contains |
|--------|---------|----------|
| root | `com.socialpublisher.cloud` | Application and WAR |
| `api` | `.cloud.api` | Interfaces and domain types |
| `impl` | `.cloud.impl` | Platform adapters, services, JPA |
| `rest` | `.cloud.rest` | Controllers, errors, API key filter |
| `rest-base` | | `social-publisher.yaml`, the API contract |
| `mcp` | `.cloud.mcp` | MCP tools (not implemented) |

`rest` and `mcp` depend on `api`, never on `impl`. `gradle.properties` holds the project details and versions; `dependencies.gradle` names the dependencies.

## Build
`gradle build` produces `build/libs/social-publisher-<buildNo>.war`. `buildNo` is a UTC timestamp, so it always increases without editing a file; `-PbuildNo=42` overrides it. The [Docker image](docker.md) deploys the WAR on Tomcat.

## Redirect address
`OAUTH_REDIRECT_BASE` + `/callback/{platform}` is registered in each developer app.

| Choice | Use when |
|--------|----------|
| `http://localhost:8080/social-publisher` (default) | The platform accepts it (YouTube does) |
| Paste a dashboard token (`PUT /api/accounts/{platform}/token`) | Connecting your own account |
| `https://ravi115.github.io/social-publisher` | The platform insists on HTTPS |

No cloud resources are created. The GitHub Pages pages (`docs/callback/`) only forward the browser to `localhost`; the login code appears in GitHub's request logs and is useless without your client secret. On a remote VM, use `ssh -L 8080:localhost:8080`. Forks should publish their own pages.

See [low level design](lld.md).
