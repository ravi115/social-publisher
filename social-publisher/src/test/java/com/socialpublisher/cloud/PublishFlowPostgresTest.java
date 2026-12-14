package com.socialpublisher.cloud;

import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** The same flow on Postgres. */
@Testcontainers
class PublishFlowPostgresTest extends PublishFlowTest {
    @Container
    @ServiceConnection
    static PostgreSQLContainer database = new PostgreSQLContainer("postgres:17-alpine");
}
