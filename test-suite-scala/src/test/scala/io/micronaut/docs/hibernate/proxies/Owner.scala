package io.micronaut.docs.hibernate.proxies

// tag::imports[]
import io.micronaut.configuration.hibernate.jpa.proxy.GenerateProxy
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.Id

import scala.compiletime.uninitialized
// end::imports[]

// tag::clazz[]
@Entity
@GenerateProxy
class Owner:

  @Id
  @GeneratedValue
  var id: java.lang.Long = uninitialized

  var name: String = uninitialized
// end::clazz[]
