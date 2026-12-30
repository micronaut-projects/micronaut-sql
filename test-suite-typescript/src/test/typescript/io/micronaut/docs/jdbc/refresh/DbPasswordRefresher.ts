// tag::imports[]
import { ApplicationContext } from "java:io.micronaut.context";
import { Value } from "java:io.micronaut.context.annotation";
import { OneObject } from "java:io.micronaut.context.typescript";
import { RefreshEvent } from "java:io.micronaut.runtime.context.scope.refresh";
import { Scheduled } from "java:io.micronaut.scheduling.annotation";
import { Singleton } from "java:jakarta.inject";
import { DbSecretStore } from "./DbSecretStore";
// end::imports[]
import { Requires } from "java:io.micronaut.context.annotation";

@Requires({ property: "spec.name", value: "DbPasswordRefresherTest" })
// tag::clazz[]
@OneObject
@Singleton
export class DbPasswordRefresher {

    constructor(
        @Value("${datasources.default.password}") private currentPassword: string,
        private readonly applicationContext: ApplicationContext,
        private readonly secretStore: DbSecretStore
    ) {
    }

    @Scheduled({ cron: "0 * * * * *" }) // Runs every minute
    refresh(): void {
        const password = this.getSecretDbPassword(); // Read from Vault, Secret Service, etc.
        if (password && password !== this.currentPassword) {
            // This refresh() call is required before publishing event since datasources.default.password
            // needs to be refreshed in the application configuration
            this.applicationContext.getEnvironment().refresh();
            // publishEvent with such RefreshEvent will trigger connection pool update and old connections eviction
            // The datasource event handler for this event will get actual password from the
            // application configuration that has been refreshed in refresh() call above
            // and sending such event without prior calling refresh() will not work properly.
            // Only the changed key matters, the event value is not used: do not put the secret into the event.
            this.applicationContext.publishEvent(new RefreshEvent({ "datasources.default.password": "<redacted>" }));
            this.currentPassword = password;
        }
    }

    private getSecretDbPassword(): string | null {
        return this.secretStore.currentPassword();
    }
}
// end::clazz[]
