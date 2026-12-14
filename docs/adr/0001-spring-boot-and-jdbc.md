# ADR 0001: Spring Boot with plain JDBC

**Status:** Accepted (2026-12-14)

**Context:** A small REST service with three tables, requested in Java Spring Boot.

**Decision:** Spring Boot 4.2 on Java 25, `JdbcClient` and Flyway; no ORM.

**Consequences:** SQL is visible and short. Mapping is written by hand.
