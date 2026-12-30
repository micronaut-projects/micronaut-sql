package io.micronaut.docs.hibernate.graalvm

// tag::imports[]
import io.micronaut.core.annotation.ReflectiveAccess
import jakarta.persistence.Embeddable
// end::imports[]

// tag::clazz[]
@Embeddable
@ReflectiveAccess
case class OrderId(var region: String, var number: Long):

  def this() = this(null, 0) // Hibernate creates the identifier with this constructor
// end::clazz[]
