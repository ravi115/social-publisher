# Changelog
## 0.1.0 (2026-12-14)
- OAuth connect, encrypted tokens, publish to YouTube, LinkedIn and Instagram, Swagger UI, Docker.
- Split into Gradle modules; API contract moved to `rest-base`.
- JPA with H2 by default (PostgreSQL, MySQL); Flyway removed. WAR on a Tomcat image. Base package `com.socialpublisher.cloud`.
- MIT license; GitHub Pages login redirect; pasted Instagram tokens are renewed.
- Context path `/social-publisher`; requirements and low level design documented.
- Logs with stack traces and secret masking throughout.
- One login flow and one HTTPS redirect base; removed the pasted-token endpoint and GitHub Pages redirect; every platform accepts `file` or `mediaUrl`.
