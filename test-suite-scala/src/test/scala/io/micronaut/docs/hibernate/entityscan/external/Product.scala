package io.micronaut.docs.hibernate.entityscan.external

import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.Id

import scala.compiletime.uninitialized

@Entity
class Product:

  @Id
  @GeneratedValue
  var id: java.lang.Long = uninitialized

  var name: String = uninitialized
