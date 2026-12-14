# Product requirements

## Purpose
One self-hosted service, shipped as a Docker image, that publishes to YouTube, LinkedIn and Instagram.

## Agreed requirements
| Requirement | Status |
|-------------|--------|
| One image tag that runs on x86 and ARM | Dockerfile ready; multi-platform publish not done |
| Tomcat image from a WAR ([docker.md](docker.md)) | Done |
| Runs with `docker run` alone; Compose is an optional extra | Done (needs two secrets) |
| H2 by default; PostgreSQL and MySQL supported | Done |
| Platform client ID and secret from environment variables or the API | Environment only |
| Free login without cloud resources: `localhost`, a pasted token, or the GitHub Pages redirect | Done, not tried against a real platform |
| R2/S3 is needed only when uploading, never to start the service | Optional today, read from environment |
| MCP server | Empty module |

## Out of scope for now
Scheduling, LinkedIn company pages, carousels, stories, multiple users.

## Open questions
- R2/S3 details: sent with each upload request, or saved once through the API? A presigned link passed as `mediaUrl` already works with no storage settings.
- Docker Hub repository name, and public or private.
