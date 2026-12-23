import { MicronautTest } from "java:io.micronaut.test.extensions.junit5.annotation";
import { Inject } from "java:jakarta.inject";
import { Assertions, Test } from "java:org.junit.jupiter.api";
import { InventoryService } from "./InventoryService";

@MicronautTest({ transactional: false })
export class MultipleDataSourcesTest {

    @Inject
    private inventoryService!: InventoryService;

    @Test
    testQualifiedDataSourcesAreInjected(): void {
        Assertions.assertTrue(this.inventoryService.defaultUrl().includes("mem:default"));
        Assertions.assertTrue(this.inventoryService.warehouseUrl().includes("mem:warehouse"));
    }
}
