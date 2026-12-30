package io.micronaut.docs.hibernate.session

import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.Id

import scala.compiletime.uninitialized

@Entity
class Book(var title: String):

  def this() = this(null)

  @Id
  @GeneratedValue
  var id: java.lang.Long = uninitialized
