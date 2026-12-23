package io.micronaut.docs.hibernate.proxies

// tag::imports[]
import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.Id
import jakarta.persistence.ManyToOne

import scala.compiletime.uninitialized
// end::imports[]

// tag::clazz[]
@Entity
class Pet:

  @Id
  @GeneratedValue
  var id: java.lang.Long = uninitialized

  var name: String = uninitialized

  @ManyToOne(fetch = FetchType.LAZY)
  var owner: Owner = uninitialized
// end::clazz[]
