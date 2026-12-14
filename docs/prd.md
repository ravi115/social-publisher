# Product requirements

## Purpose
An extensible, self-hosted service that publishes content to YouTube, LinkedIn and Instagram. It signs you in on each platform, stores the tokens in a database and ships as a Docker image that others can fork and install.

## Design rules (mandatory)
1. The solution and code are uniform and generic. A platform's limitation is solved for all platforms the same way, never with a per-platform exception.
2. Every platform uses the same redirect URL pattern from one setting.
3. Production design only: no shortcuts.

## Requirements
| # | Requirement | Status |
|---|-------------|--------|
| R1 | Publish to Instagram, YouTube and LinkedIn; adding a platform is easy | Built; not tried against real platforms |
| R2 | Sign in on the platform's page; tokens stored in the database | Built |
| R3 | Java Spring Boot with working Swagger documentation | Done |
| R4 | Every endpoint under the context path `/social-publisher` | Done |
| R5 | Multi-module Gradle layout and base package ([architecture](architecture.md)) | Done |
| R6 | Build produces `social-publisher-<buildNo>.war`, build number always increasing | Done |
| R7 | Tomcat Docker image from that WAR ([docker.md](docker.md)) | Done |
| R8 | The image is independent: `docker run` is enough; Compose only as an optional extra | Done (needs two secrets and the public HTTPS address); no Compose file yet |
| R9 | One generic image tag for any machine | Dockerfile ready; not published |
| R10 | The registry page says what the image does and what it needs | Label and docker.md done; Docker Hub page not published |
| R11 | Built-in H2; portable to other relational databases; schema created and updated at startup; no Flyway ([database](database.md)) | Done for H2, PostgreSQL, MySQL |
| R12 | Platform keys from Docker environment variables, never from a project `.env` file | Done |
| R13 | Alternatively set the keys once through a Swagger API, without needing Redis | Not built |
| R14 | R2/S3 details are input for an upload, never needed to start the service | Storage is only needed to upload a file to Instagram; settings still come from environment variables |
| R15 | One login flow and redirect pattern for all platforms, no cloud resources to create | Done; not tried against a real platform ([architecture](architecture.md)) |
| R16 | Public repository, MIT license, installable from a fork | License done; visibility to be changed on GitHub |
| R17 | Project skills and documents in `.claude/` and `docs/`, including product, architecture and low level design | Done |
| R18 | Styled HTML from the design documents using the UI/UX Pro Max skill | Skill installed; no HTML generated at present |
| R19 | MCP interface | Empty module |

## Out of scope for now
Scheduling, LinkedIn company pages, carousels, stories, multiple users.

## Open questions
- R14: are R2/S3 details sent with each upload, or saved once through the API? A `mediaUrl` needs no storage settings.
- Docker Hub repository name.

## Logging
Proper logs everywhere, with stack traces for errors, and no secrets in them ([docker.md](docker.md)).
