// tag::imports[]
import { PoolDataSourceCustomizer } from "java:io.micronaut.configuration.jdbc.ucp";
import { OneObject } from "java:io.micronaut.context.typescript";
import { Singleton } from "java:jakarta.inject";
import { ConnectionCreationInformation } from "java:oracle.ucp";
import { PoolDataSource } from "java:oracle.ucp.jdbc";
import type { int } from "micronaut";
// end::imports[]

// tag::clazz[]
@OneObject
@Singleton
export class ConnectionCreationCounter implements PoolDataSourceCustomizer {

    private created: int = 0;

    customize(dataSourceName: string, pool: PoolDataSource): void { // <1>
        if (dataSourceName === "default") {
            pool.registerConnectionCreationConsumer(info => this.onCreated(info)); // <2>
        }
    }

    private onCreated(info: ConnectionCreationInformation): void {
        if (info.getStatus() === ConnectionCreationInformation.Status.SUCCESS) {
            this.created++;
        }
    }

    getCreated(): int {
        return this.created;
    }
}
// end::clazz[]
