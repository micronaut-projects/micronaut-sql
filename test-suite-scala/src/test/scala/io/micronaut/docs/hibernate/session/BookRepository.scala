package io.micronaut.docs.hibernate.session

// tag::imports[]
import io.micronaut.transaction.annotation.Transactional
import jakarta.inject.Singleton
import jakarta.persistence.EntityManager
import jakarta.persistence.PersistenceContext

import scala.compiletime.uninitialized
// end::imports[]

// tag::clazz[]
@Singleton
class BookRepository:

  @PersistenceContext
  var entityManager: EntityManager = uninitialized // <1>

  @PersistenceContext(name = "other")
  var otherManager: EntityManager = uninitialized // <2>

  @Transactional // <3>
  def save(title: String): Book =
    val book = Book(title)
    entityManager.persist(book)
    book

  @Transactional("other") // <4>
  def saveToOther(title: String): Book =
    val book = Book(title)
    otherManager.persist(book)
    book

  @Transactional(readOnly = true)
  def findById(id: Long): Book =
    entityManager.find(classOf[Book], id)

  @Transactional(value = "other", readOnly = true)
  def findInOtherById(id: Long): Book =
    otherManager.find(classOf[Book], id)
// end::clazz[]
