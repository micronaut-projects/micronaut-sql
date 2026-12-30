package io.micronaut.docs.hibernate.graalvm

// tag::imports[]
import jakarta.persistence.EmbeddedId
import jakarta.persistence.Entity
import jakarta.persistence.Table

import scala.compiletime.uninitialized
// end::imports[]

// tag::clazz[]
@Entity
@Table(name = "orders")
class Order:

  @EmbeddedId
  var id: OrderId = uninitialized

  var customer: String = uninitialized
// end::clazz[]
