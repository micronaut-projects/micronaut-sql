package example.micronaut

import io.micronaut.test.extensions.junit5.annotation.MicronautTest
import jakarta.inject.Inject
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

import javax.sql.DataSource
import scala.compiletime.uninitialized
import scala.util.Using

@MicronautTest(transactional = false)
class ConnectionCreationCounterTest:

  @Inject
  var dataSource: DataSource = uninitialized

  @Inject
  var counter: ConnectionCreationCounter = uninitialized

  @Test
  def customizerSeesCreatedConnections(): Unit =
    Using.resource(dataSource.getConnection): connection =>
      assertTrue(connection.isValid(1))

    assertTrue(counter.getCreated > 0)
