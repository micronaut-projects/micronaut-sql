import { BeanIntrospector } from "java:io.micronaut.core.beans";
import { Product } from "java:io.micronaut.docs.hibernate.entityscan.external";
import { MicronautTest } from "java:io.micronaut.test.extensions.junit5.annotation";
import { Inject } from "java:jakarta.inject";
import { SessionFactory } from "java:org.hibernate";
import { Assertions, Test } from "java:org.junit.jupiter.api";

@MicronautTest({ transactional: false })
export class EntityScanTest {

    @Inject
    private sessionFactory!: SessionFactory;

    @Test
    testIntrospectedPackageIsScanned(): void {
        Assertions.assertTrue(BeanIntrospector.SHARED.findIntrospection(Product).isPresent());
        Assertions.assertEquals("Product", this.sessionFactory.getMetamodel().entity(Product).getName());
    }
}
