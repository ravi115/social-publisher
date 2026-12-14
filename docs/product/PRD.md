# Product Requirements (PRD)

Status: Draft v0.1 · Date: 2026-12-14

## Problem
Publishing the same work to YouTube, LinkedIn and Instagram means three apps and three manual uploads, or a paid middleman that holds your tokens.

## Users
One person publishing to their own accounts from their own machine. Multi-user hosting is out of scope for v1.

## Goals
1. Connect an account once through the platform's own login page.
2. Publish an image, video or text post through one REST API with Swagger docs.
3. Keep tokens encrypted in the user's own Postgres.
4. Add a new platform by adding one adapter.

## Functional requirements
| ID | Requirement | v1 |
|----|-------------|----|
| F1 | OAuth login per platform, one-time `state` check | Yes |
| F2 | Paste a dashboard-generated token | Yes |
| F3 | YouTube video upload, private by default | Yes |
| F4 | LinkedIn personal post: text, image, video | Yes |
| F5 | Instagram image and Reel | Yes |
| F6 | Post status and history | Yes |
| F7 | Idempotency key to prevent double posting | Yes |
| F8 | Scheduling | No |
| F9 | LinkedIn company pages, carousels, stories | No |
| F10 | Web upload screen | No |

## Non-functional requirements
- Tokens never appear in API responses or logs.
- API reachable only from the local machine; `/api/**` needs an API key.
- No automatic retry of a publish.
- Uploads up to 500 MB.

## Success criteria
A real post reaches each of the three platforms from Swagger UI. **Not yet verified:** it needs developer apps and credentials.

## Roadmap
Scheduler, upload screen, company pages, carousels, TikTok.
