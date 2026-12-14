# ADR 0003: AES-GCM for tokens at rest

**Status:** Accepted (2026-12-14)

**Context:** A database dump must not expose account access.

**Decision:** Encrypt in the application with a 32-byte key from the environment.

**Consequences:** Losing the key means reconnecting every account. No key rotation yet.
