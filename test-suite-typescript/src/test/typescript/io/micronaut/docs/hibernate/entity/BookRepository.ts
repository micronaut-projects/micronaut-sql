import { Book } from "java:io.micronaut.docs.hibernate.entity";
import { Transactional } from "java:io.micronaut.transaction.annotation";
import { Singleton } from "java:jakarta.inject";
import { EntityManager, PersistenceContext } from "java:jakarta.persistence";
import type { long } from "micronaut";

@Singleton
export class BookRepository {

    @PersistenceContext
    private entityManager!: EntityManager;

    @Transactional
    save(title: string): Book {
        const book = new Book(title);
        this.entityManager.persist(book);
        return book;
    }

    @Transactional
    rename(id: long, title: string): void {
        this.entityManager.find(Book, id)!.setTitle(title);
    }

    @Transactional({ readOnly: true })
    findTitle(id: long): string | null {
        return this.entityManager.find(Book, id)?.getTitle() ?? null;
    }
}
