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
| `social-publisher` | Main class, `application.yml`, end-to-end test |
| `api` | Interfaces and domain types |
| `impl` | Platform adapters, services, storage, database |
| `rest` | Controllers, error mapping, API key filter |
| `rest-base` | `social-publisher.yaml`, the API contract |
| `mcp` | MCP tools (not implemented) |

`rest` and `mcp` depend on `api`, never on `impl`.

## Login
`/connect/{platform}` sends the browser to the platform. The callback returns to the app, which exchanges the code and stores encrypted tokens.

## HTTPS callback (planned)
1. `OAUTH_REDIRECT_BASE` is an HTTPS URL: use it, no Lambda.
2. Otherwise, if AWS credentials are present: create a Lambda Function URL that redirects the browser to the app.
3. Otherwise: `http://localhost:8080`. Instagram will not accept this.

The Lambda option needs IAM rights to create a function and its role, and an app address the browser can reach (not `localhost` on a remote VM).

## Packaging
Gradle builds `social-publisher-<buildNo>.war`; the [Docker image](docker.md) deploys it on Tomcat. Base package: `com.socialpublisher.cloud`, with `.api`, `.impl`, `.rest` and `.mcp` per module.
