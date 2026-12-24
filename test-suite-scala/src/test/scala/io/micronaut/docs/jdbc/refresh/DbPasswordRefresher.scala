package io.micronaut.docs.jdbc.refresh

// tag::imports[]
import io.micronaut.context.ApplicationContext
import io.micronaut.context.annotation.Value
import io.micronaut.runtime.context.scope.refresh.RefreshEvent
import io.micronaut.scheduling.annotation.Scheduled
import jakarta.inject.Singleton

import java.util
// end::imports[]
import io.micronaut.context.annotation.Requires

@Requires(property = "spec.name", value = "DbPasswordRefresherTest")
// tag::clazz[]
@Singleton
class DbPasswordRefresher(
  @Value("${datasources.default.password}") initialPassword: String,
  applicationContext: ApplicationContext,
  secretStore: DbSecretStore
):
  private var currentPassword = initialPassword

  @Scheduled(cron = "0 * * * * *") // Runs every minute
  def refresh(): Unit =
    for password <- secretDbPassword if password.nonEmpty && password != currentPassword do // Read from Vault, Secret Service, etc.
      // This refresh() call is required before publishing event since datasources.default.password
      // needs to be refreshed in the application configuration
      applicationContext.getEnvironment.refresh()

      // publishEvent with such RefreshEvent will trigger connection pool update and old connections eviction
      // The datasource event handler for this event will get actual password from the
      // application configuration that has been refreshed in refresh() call above
      // and sending such event without prior calling refresh() will not work properly.
      // Only the changed key matters, the event value is not used: do not put the secret into the event.
      applicationContext.publishEvent(RefreshEvent(util.Map.of("datasources.default.password", "<redacted>")))
      currentPassword = password

  private def secretDbPassword: Option[String] = secretStore.currentPassword
// end::clazz[]
