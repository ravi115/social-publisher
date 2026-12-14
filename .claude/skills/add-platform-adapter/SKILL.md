---
name: add-platform-adapter
description: Add support for a new social platform (TikTok, X, Threads...) to social-publisher.
---
1. Read the platform's current official API docs for OAuth and publishing; do not rely on memory.
2. Add the value to `api/.../Platform.java`.
3. Implement `PlatformAdapter` as a `@Component` in `impl/.../platform/`.
4. Add its client config to `AppProperties` and `application.yml`.
5. Test request building with `MockRestServiceServer`.
6. Update `social-publisher.yaml`, `docs/prd.md` and `docs/docker.md`.
