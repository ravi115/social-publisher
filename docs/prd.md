# Requirements

## Product
Publish to YouTube, LinkedIn and Instagram through one API, on the user's own accounts. New platforms must be easy to add.

## Rules
- One uniform, production design. No per-platform workarounds or shortcuts.
- Each part is designed and reviewed by the owner before it is coded.

## Technical requirements
- Java Spring Boot, multi-module Gradle, Swagger UI, context path `/social-publisher`.
- A Tomcat Docker image that runs on any VM, independent of Compose.
- H2 by default, portable to other relational databases; JPA creates and updates the schema.
- Logs with stack traces, never secrets.

## Current parts
1. Platform registration.
2. Sign-in and accounts, with a simple page listing the platforms and a Connect button for each.

See [database](database.md) and [API](api.md).

## Permissions
Ask users only for what publishing needs.
