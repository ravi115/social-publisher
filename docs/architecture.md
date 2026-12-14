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
All platforms use one pattern from one setting:

```
OAUTH_REDIRECT_BASE + /callback/{platform}
```

In production `OAUTH_REDIRECT_BASE` is the app's own HTTPS address, for example `https://publisher.example.com/social-publisher`. Platforms are never configured with different bases.

### Not yet conforming (to be decided)
| Item | Why it breaks the design rules |
|------|--------------------------------|
| Default base is `http://localhost:8080/social-publisher` | Not a production address |
| GitHub Pages redirect (`docs/callback/`) | Forwards to `localhost` and depends on the repository owner's site |
| Pasted token (`PUT /api/accounts/{platform}/token`) | A second way to connect that bypasses the login flow |
| Publishing queue held in memory | Only one instance can run |

See [low level design](lld.md).
