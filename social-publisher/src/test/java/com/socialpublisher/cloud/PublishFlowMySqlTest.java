package com.socialpublisher.cloud;

import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.mysql.MySQLContainer;

/** The same flow on MySql. */
@Testcontainers
class PublishFlowMySqlTest extends PublishFlowTest {
    @Container
    @ServiceConnection
    static MySQLContainer database = new MySQLContainer("mysql:8.4");
}
