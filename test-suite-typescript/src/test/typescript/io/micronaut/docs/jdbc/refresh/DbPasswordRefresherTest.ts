import { HikariDataSource } from "java:com.zaxxer.hikari";
import { Property } from "java:io.micronaut.context.annotation";
import { DataSourceResolver } from "java:io.micronaut.jdbc";
import { MicronautTest } from "java:io.micronaut.test.extensions.junit5.annotation";
import { Inject } from "java:jakarta.inject";
import { System } from "java:java.lang";
import { DataSource } from "java:javax.sql";
import { AfterEach, Assertions, Test } from "java:org.junit.jupiter.api";
import { DbPasswordRefresher } from "./DbPasswordRefresher";
import { DbSecretStore } from "./DbSecretStore";

@Property({ name: "spec.name", value: "DbPasswordRefresherTest" })
@MicronautTest({ transactional: false })
export class DbPasswordRefresherTest {

    @Inject
    private refresher!: DbPasswordRefresher;

    @Inject
    private secretStore!: DbSecretStore;

    @Inject
    private dataSource!: DataSource;

    @Inject
    private dataSourceResolver!: DataSourceResolver;

    @Test
    testPasswordRotation(): void {
        Assertions.assertEquals("initial", this.hikari().getPassword());

        // the secret service rotates the password, the configuration ("${db-password}") now resolves to the new value
        this.alterPassword("rotated");
        System.setProperty("db-password", "rotated");
        this.secretStore.rotate("rotated");

        this.refresher.refresh();

        Assertions.assertEquals("rotated", this.hikari().getPassword());
        const connection = this.hikari().getConnection();
        try {
            Assertions.assertEquals("SA", connection.getMetaData().getUserName());
        } finally {
            connection.close();
        }
    }

    @AfterEach
    restorePassword(): void {
        this.alterPassword("initial");
        System.clearProperty("db-password");
        this.secretStore.rotate("initial");
        this.refresher.refresh();
    }

    private hikari(): HikariDataSource {
        return this.dataSourceResolver.resolve(this.dataSource) as HikariDataSource; // unwrap the transaction-aware DataSource
    }

    private alterPassword(password: string): void {
        const connection = this.hikari().getConnection();
        try {
            connection.createStatement().execute(`ALTER USER sa SET PASSWORD '${password}'`);
        } finally {
            connection.close();
        }
    }
}
