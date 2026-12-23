package io.micronaut.docs.hibernate.graalvm

import io.micronaut.test.extensions.junit5.annotation.MicronautTest
import jakarta.inject.Inject
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

import scala.compiletime.uninitialized

@MicronautTest(transactional = false)
class EmbeddedIdTest:

  @Inject
  var orderRepository: OrderRepository = uninitialized

  @Test
  def testEmbeddedId(): Unit =
    val id = OrderId("EU", 42)
    orderRepository.save(id, "Fred")

    val order = orderRepository.findById(OrderId("EU", 42))

    assertEquals("Fred", order.customer)
    assertEquals(id, order.id)
