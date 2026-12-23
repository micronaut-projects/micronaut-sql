// tag::imports[]
import { Transactional } from "java:io.micronaut.transaction.annotation";
import { Inject, Named, Singleton } from "java:jakarta.inject";
import { DataSource } from "java:javax.sql";
// end::imports[]

// tag::clazz[]
@Singleton
export class InventoryService {

    @Inject
    private dataSource!: DataSource; // <1>

    @Inject
    @Named("warehouse")
    private warehouseDataSource!: DataSource; // <2>

    @Transactional // <3>
    defaultUrl(): string {
        return this.url(this.dataSource);
    }

    @Transactional("warehouse") // <4>
    warehouseUrl(): string {
        return this.url(this.warehouseDataSource);
    }

    private url(dataSource: DataSource): string {
        const connection = dataSource.getConnection();
        try {
            return connection.getMetaData().getURL();
        } finally {
            connection.close();
        }
    }
}
// end::clazz[]
