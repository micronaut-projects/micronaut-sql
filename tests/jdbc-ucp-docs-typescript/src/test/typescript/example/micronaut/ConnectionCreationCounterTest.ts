import { MicronautTest } from "java:io.micronaut.test.extensions.junit5.annotation";
import { Inject } from "java:jakarta.inject";
import { DataSource } from "java:javax.sql";
import { Assertions, Test } from "java:org.junit.jupiter.api";
import { ConnectionCreationCounter } from "./ConnectionCreationCounter";

@MicronautTest({ transactional: false })
export class ConnectionCreationCounterTest {

    @Inject
    private dataSource!: DataSource;

    @Inject
    private counter!: ConnectionCreationCounter;

    @Test
    customizerSeesCreatedConnections(): void {
        const connection = this.dataSource.getConnection();
        try {
            Assertions.assertTrue(connection.isValid(1));
        } finally {
            connection.close();
        }
        Assertions.assertTrue(this.counter.getCreated() > 0);
    }
}
