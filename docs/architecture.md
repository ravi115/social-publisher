# Architecture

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

| Module | Contains |
|--------|----------|
| `social-publisher` (Gradle root) | Main class, `application.yml`, end-to-end tests, WAR |
| `api` | Interfaces and domain types |
| `impl` | Platform adapters, services, storage, database |
| `rest` | Controllers, error mapping, API key filter |
| `rest-base` | `social-publisher.yaml`, the API contract |
| `mcp` | MCP tools (not implemented) |

`rest` and `mcp` depend on `api`, never on `impl`.

## Login
`/connect/{platform}` sends the browser to the platform. The callback returns to the app, which exchanges the code and stores encrypted tokens.

## Redirect address
`OAUTH_REDIRECT_BASE` + `/callback/{platform}` is registered in each developer app. No cloud resources are needed.

| Choice | Use when |
|--------|----------|
| `http://localhost:8080` (default) | The platform accepts it (YouTube does) |
| Paste a dashboard token (`PUT /api/accounts/{platform}/token`) | Connecting your own account |
| `https://ravi115.github.io/social-publisher` | The platform insists on HTTPS |

The GitHub Pages pages (`docs/callback/`) only forward the browser to `localhost:8080`. The login code appears in GitHub's request logs; it is single use and useless without your client secret. On a remote VM, reach the app through `ssh -L 8080:localhost:8080`. Forks should publish their own pages.

## Packaging
Gradle builds `social-publisher-<buildNo>.war`; the [Docker image](docker.md) deploys it on Tomcat. Base package: `com.socialpublisher.cloud`, with `.api`, `.impl`, `.rest` and `.mcp` per module.
