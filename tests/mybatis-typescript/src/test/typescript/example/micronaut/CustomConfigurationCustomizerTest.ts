import { GenreMapper } from "java:example.micronaut.mappers";
import { MicronautTest } from "java:io.micronaut.test.extensions.junit5.annotation";
import { Inject } from "java:jakarta.inject";
import { SqlSessionFactory } from "java:org.apache.ibatis.session";
import { Assertions, Test } from "java:org.junit.jupiter.api";

@MicronautTest
export class CustomConfigurationCustomizerTest {

    @Inject
    private sqlSessionFactory!: SqlSessionFactory;

    @Test
    testCustomizerIsApplied(): void {
        Assertions.assertTrue(this.sqlSessionFactory.getConfiguration().isMapUnderscoreToCamelCase());
    }

    @Test
    testListedMappersAreRegistered(): void {
        Assertions.assertTrue(this.sqlSessionFactory.getConfiguration().hasMapper(GenreMapper));
    }
}
