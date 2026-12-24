package io.micronaut.docs.jdbc.refresh

import com.zaxxer.hikari.HikariDataSource
import io.micronaut.context.annotation.Property
import io.micronaut.jdbc.DataSourceResolver
import io.micronaut.test.extensions.junit5.annotation.MicronautTest
import jakarta.inject.Inject
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

import javax.sql.DataSource
import scala.compiletime.uninitialized
import scala.util.Using

@Property(name = "spec.name", value = "DbPasswordRefresherTest")
@MicronautTest(transactional = false)
class DbPasswordRefresherTest:

  @Inject
  var refresher: DbPasswordRefresher = uninitialized

  @Inject
  var secretStore: DbSecretStore = uninitialized

  @Inject
  var dataSource: DataSource = uninitialized

  @Inject
  var dataSourceResolver: DataSourceResolver = uninitialized

  @Test
  def testPasswordRotation(): Unit =
    assertEquals("initial", hikari.getPassword)

    // the secret service rotates the password, the configuration ("${db-password}") now resolves to the new value
    alterPassword("rotated")
    System.setProperty("db-password", "rotated")
    secretStore.rotate("rotated")
    refresher.refresh()

    assertEquals("rotated", hikari.getPassword)
    Using.resource(hikari.getConnection): connection =>
      assertEquals("SA", connection.getMetaData.getUserName)

  @AfterEach
  def restorePassword(): Unit =
    alterPassword("initial")
    System.clearProperty("db-password")
    secretStore.rotate("initial")
    refresher.refresh()

  // unwrap the transaction-aware DataSource
  private def hikari: HikariDataSource =
    dataSourceResolver.resolve(dataSource).asInstanceOf[HikariDataSource]

  private def alterPassword(password: String): Unit =
    Using.Manager { use =>
      use(use(hikari.getConnection).createStatement()).execute(s"ALTER USER sa SET PASSWORD '$password'")
    }.get
