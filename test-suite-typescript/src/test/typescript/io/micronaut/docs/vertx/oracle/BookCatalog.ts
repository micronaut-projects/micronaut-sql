// tag::imports[]
import { Pool, Tuple } from "java:io.vertx.sqlclient";
import { Singleton } from "java:jakarta.inject";
import type { long } from "micronaut";
// end::imports[]

// tag::clazz[]
@Singleton
export class BookCatalog {

    constructor(private readonly pool: Pool) { // <1>
    }

    async findTitle(id: long): Promise<string> {
        const rows = await this.pool.preparedQuery("SELECT title FROM book WHERE id = ?") // <2>
            .execute(Tuple.of(id))
            .toCompletionStage();
        return rows.iterator().next().getString("TITLE");
    }
}
// end::clazz[]
