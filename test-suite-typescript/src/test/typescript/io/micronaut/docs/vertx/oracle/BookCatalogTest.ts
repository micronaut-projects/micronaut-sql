import { MicronautTest } from "java:io.micronaut.test.extensions.junit5.annotation";
import { Pool } from "java:io.vertx.sqlclient";
import { Inject } from "java:jakarta.inject";
import { Assertions, Test } from "java:org.junit.jupiter.api";
import { BookCatalog } from "./BookCatalog";

// The Oracle Free container properties are supplied by the Java example.vertx.oracle.OracleTestConfigurer
// of the "vertx-oracle" environment.
@MicronautTest({ transactional: false, environments: ["vertx-oracle"] })
export class BookCatalogTest {

    @Inject
    private pool!: Pool;

    @Inject
    private bookCatalog!: BookCatalog;

    @Test
    async findsATitleThroughTheVertxOracleClient(): Promise<void> {
        await this.pool.query("CREATE TABLE book (id NUMBER PRIMARY KEY, title VARCHAR2(100))").execute().toCompletionStage();
        await this.pool.query("INSERT INTO book VALUES (1, 'The Stand')").execute().toCompletionStage();

        Assertions.assertEquals("The Stand", await this.bookCatalog.findTitle(1));
    }
}
