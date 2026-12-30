package io.micronaut.docs.jdbc.transactions

import io.micronaut.test.extensions.junit5.annotation.MicronautTest
import jakarta.inject.Inject
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

import scala.compiletime.uninitialized

@MicronautTest(transactional = false)
class BookRepositoryTest:

  @Inject
  var bookRepository: BookRepository = uninitialized

  @Test
  def testSaveBookInTransaction(): Unit =
    bookRepository.createTable()
    val before = bookRepository.count()

    bookRepository.saveBook(Book("The Stand", 1000))

    assertEquals(before + 1, bookRepository.count())
