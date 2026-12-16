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

## Connecting an account
One flow for every platform: `/connect/{platform}`, sign in, return to the callback. There is no other way to connect.

```
OAUTH_REDIRECT_BASE + /callback/{platform}
```

`OAUTH_REDIRECT_BASE` is required and must be the app's public HTTPS address, for example `https://publisher.example.com/social-publisher`. The app does not start without it. HTTPS is terminated in front of the container by a reverse proxy or load balancer, so the installer needs a domain name and a certificate.

The callback is not on GitHub Pages (`ravi115.github.io/social-publisher`, removed 2026-12-14). Pages serves static files only, so it cannot run the app or exchange the login code; its pages only forwarded the browser to `localhost`, which broke the one-HTTPS-address rule.

## Publishing
One input for every platform: a `file` or a public HTTPS `mediaUrl` (or text only where the platform allows it). Platforms that fetch media themselves receive the caller's URL, or a staged R2/S3 copy of an uploaded file. Each adapter declares that need and its token refresh window; services have no per-platform branches.

## Not yet production grade
The publishing queue is held in memory: a restart interrupts posts, and only one instance can run.

See [low level design](lld.md).
