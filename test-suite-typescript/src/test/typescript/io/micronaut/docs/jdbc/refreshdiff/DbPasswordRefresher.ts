// tag::imports[]
import { ApplicationContext } from "java:io.micronaut.context";
import { RefreshEvent } from "java:io.micronaut.runtime.context.scope.refresh";
import { Scheduled } from "java:io.micronaut.scheduling.annotation";
import { Singleton } from "java:jakarta.inject";
// end::imports[]
import { Requires } from "java:io.micronaut.context.annotation";

@Requires({ property: "spec.name", value: "DbPasswordDiffRefresherTest" })
// tag::clazz[]
@Singleton
export class DbPasswordRefresher {

    constructor(private readonly applicationContext: ApplicationContext) {
    }

    @Scheduled({ cron: "0 * * * * *" })
    refresh(): void {
        // refreshAndDiff() reloads config values (Vault, Secret, etc.), updates the application configuration
        // and returns the changed keys. When ${DB_PASSWORD} changes, the properties that reference it,
        // such as datasources.default.password, are reported as changed too.
        const changes = this.applicationContext.getEnvironment().refreshAndDiff();
        if (!changes.isEmpty()) {
            // The values in the changes are the previous values, which may be secrets, and refresh event
            // listeners only need the changed keys, so publish the keys with redacted values.
            // The datasource event handler for this event will get actual password from the
            // application configuration that has been refreshed in refreshAndDiff() call above
            const changedKeys: Record<string, string> = {};
            for (const key of changes.keySet()) {
                changedKeys[key] = "<redacted>";
            }
            this.applicationContext.publishEvent(new RefreshEvent(changedKeys));
        }
    }
}
// end::clazz[]
