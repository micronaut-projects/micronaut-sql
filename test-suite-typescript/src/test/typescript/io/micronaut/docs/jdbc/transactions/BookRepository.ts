// tag::imports[]
import { Singleton } from "java:jakarta.inject";
import { Transactional } from "java:jakarta.transaction";
import { DataSource } from "java:javax.sql";
import type { int } from "micronaut";
import { Book } from "./Book";
// end::imports[]

// tag::clazz[]
@Singleton
export class BookRepository {

    constructor(private readonly dataSource: DataSource) { // <1>
    }

    @Transactional // <2>
    saveBook(book: Book): void {
        const connection = this.dataSource.getConnection(); // <3>
        try {
            const statement = connection.prepareStatement("INSERT INTO books (title, pages) VALUES (?, ?)");
            statement.setString(1, book.title);
            statement.setInt(2, book.pages);
            statement.executeUpdate();
        } finally {
            connection.close();
        }
    }
    // end::clazz[]

    @Transactional
    saveAndFail(book: Book): void {
        this.saveBook(book);
        throw new Error("rolled back");
    }

    @Transactional
    createTable(): void {
        const connection = this.dataSource.getConnection();
        try {
            connection.createStatement().execute("CREATE TABLE IF NOT EXISTS books (id BIGINT AUTO_INCREMENT PRIMARY KEY, title VARCHAR(255) NOT NULL, pages INT NOT NULL)");
        } finally {
            connection.close();
        }
    }

    @Transactional
    count(): int {
        const connection = this.dataSource.getConnection();
        try {
            const resultSet = connection.createStatement().executeQuery("SELECT COUNT(*) FROM books");
            resultSet.next();
            return resultSet.getInt(1);
        } finally {
            connection.close();
        }
    }
    // tag::clazz[]
}
// end::clazz[]
