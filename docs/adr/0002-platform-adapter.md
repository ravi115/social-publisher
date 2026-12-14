# ADR 0002: One adapter per platform

**Status:** Accepted (2026-12-14)

**Context:** More platforms will be added.

**Decision:** All platform behaviour sits behind `PlatformAdapter`; Spring collects the implementations.

**Consequences:** A new platform is one class plus an enum value and config. Carousels or scheduling will widen `PublishCommand`.
