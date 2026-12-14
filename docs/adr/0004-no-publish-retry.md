# ADR 0004: No automatic retry of publishing

**Status:** Accepted (2026-12-14)

**Context:** A timeout does not prove that nothing was posted.

**Decision:** Never retry. Interrupted posts are marked `UNKNOWN`.

**Consequences:** Some failures need a manual resend after checking the platform.
