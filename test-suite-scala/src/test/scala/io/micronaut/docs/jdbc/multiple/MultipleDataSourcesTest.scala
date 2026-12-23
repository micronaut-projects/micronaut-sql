package io.micronaut.docs.jdbc.multiple

import io.micronaut.test.extensions.junit5.annotation.MicronautTest
import jakarta.inject.Inject
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

import scala.compiletime.uninitialized

@MicronautTest(transactional = false)
class MultipleDataSourcesTest:

  @Inject
  var inventoryService: InventoryService = uninitialized

  @Test
  def testQualifiedDataSourcesAreInjected(): Unit =
    assertTrue(inventoryService.defaultUrl().contains("mem:default"))
    assertTrue(inventoryService.warehouseUrl().contains("mem:warehouse"))
