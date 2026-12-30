package io.micronaut.docs.hibernate.graalvm

import io.micronaut.transaction.annotation.Transactional
import jakarta.inject.Singleton
import jakarta.persistence.EntityManager
import jakarta.persistence.PersistenceContext

import scala.compiletime.uninitialized

@Singleton
class OrderRepository:

  @PersistenceContext
  var entityManager: EntityManager = uninitialized

  @Transactional
  def save(id: OrderId, customer: String): Order =
    val order = Order()
    order.id = id
    order.customer = customer
    entityManager.persist(order)
    order

  @Transactional(readOnly = true)
  def findById(id: OrderId): Order = entityManager.find(classOf[Order], id)
