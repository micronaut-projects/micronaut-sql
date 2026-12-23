import { MicronautTest } from "java:io.micronaut.test.extensions.junit5.annotation";
import { Inject } from "java:jakarta.inject";
import { Assertions, Test } from "java:org.junit.jupiter.api";
import { BookRepository } from "./BookRepository";

// The entity is written in Java: Hibernate needs the object it is given, and data of TypeScript is copied.
@MicronautTest({ transactional: false })
export class BookRepositoryTest {

    @Inject
    private bookRepository!: BookRepository;

    @Test
    testJavaEntityIsUsedFromTypeScript(): void {
        const id = this.bookRepository.save("The Stand").getId();
        Assertions.assertNotNull(id);
        Assertions.assertEquals("The Stand", this.bookRepository.findTitle(id!));

        this.bookRepository.rename(id!, "It"); // Hibernate saves the change of a managed entity

        Assertions.assertEquals("It", this.bookRepository.findTitle(id!));
    }

    @Test
    testUnknownBookHasNoTitle(): void {
        Assertions.assertNull(this.bookRepository.findTitle(-1));
    }
}
