import { MicronautTest } from "java:io.micronaut.test.extensions.junit5.annotation";
import { Inject } from "java:jakarta.inject";
import { Assertions, Test } from "java:org.junit.jupiter.api";
import { Book } from "./Book";
import { BookRepository } from "./BookRepository";

@MicronautTest({ transactional: false })
export class BookRepositoryTest {

    @Inject
    private bookRepository!: BookRepository;

    @Test
    testSaveBookInTransaction(): void {
        this.bookRepository.createTable();
        const before = this.bookRepository.count();

        this.bookRepository.saveBook(new Book("The Stand", 1000));

        Assertions.assertEquals(before + 1, this.bookRepository.count());
    }

    @Test
    testFailureRollsBack(): void {
        this.bookRepository.createTable();
        const before = this.bookRepository.count();

        let failure = "";
        try {
            this.bookRepository.saveAndFail(new Book("The Stand", 1000));
        } catch (error) {
            failure = String(error);
        }

        // the failure that saveAndFail throws after its insert
        Assertions.assertTrue(failure.includes("rolled back"), failure);
        Assertions.assertEquals(before, this.bookRepository.count());
    }
}
