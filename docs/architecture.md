# Architecture

Multi-module Gradle project (Java 25, Spring Boot 4.2), packaged as a WAR and run on Tomcat.

| Module | Holds | Package |
|---|---|---|
| root (`social-publisher/`) | The application and its configuration | `com.socialpublisher.cloud` |
| `api` | Shared types and interfaces | `com.socialpublisher.cloud.api` |
| `impl` | Implementation | `com.socialpublisher.cloud.impl` |
| `rest` | Controllers and filters | `com.socialpublisher.cloud.rest` |
| `rest-base` | `social-publisher.yaml`, the Swagger document | none |
| `mcp` | MCP definition and implementation | `com.socialpublisher.cloud.mcp` |

Build: `gradle build` produces `build/libs/social-publisher-<buildNo>.war`. `buildNo` is a UTC timestamp; `-PbuildNo=42` overrides it.

Built today: startup, API key check, request logging, encryption, Swagger UI. The design is being redone one part at a time, starting with [platform registration](database.md).
