package io.micronaut.docs.jdbc.transactions

// tag::imports[]
import jakarta.inject.Singleton
import jakarta.transaction.Transactional

import javax.sql.DataSource
import scala.util.Using
// end::imports[]

// tag::clazz[]
@Singleton
class BookRepository(dataSource: DataSource): // <1>

  @Transactional // <2>
  def saveBook(book: Book): Unit =
    Using.Manager { use =>
      val connection = use(dataSource.getConnection) // <3>
      val statement = use(connection.prepareStatement("INSERT INTO books (title, pages) VALUES (?, ?)"))
      statement.setString(1, book.title)
      statement.setInt(2, book.pages)
      statement.executeUpdate()
    }.get
  // end::clazz[]

  @Transactional
  def createTable(): Unit =
    Using.Manager { use =>
      use(use(dataSource.getConnection).createStatement()).execute(
        "CREATE TABLE IF NOT EXISTS books (id BIGINT AUTO_INCREMENT PRIMARY KEY, title VARCHAR(255) NOT NULL, pages INT NOT NULL)"
      )
    }.get

  @Transactional
  def count(): Int =
    Using.Manager { use =>
      val statement = use(use(dataSource.getConnection).createStatement())
      val resultSet = use(statement.executeQuery("SELECT COUNT(*) FROM books"))
      resultSet.next()
      resultSet.getInt(1)
    }.get
