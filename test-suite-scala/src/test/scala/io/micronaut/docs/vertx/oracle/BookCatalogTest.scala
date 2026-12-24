package io.micronaut.docs.vertx.oracle

import io.micronaut.context.ApplicationContext
import io.vertx.sqlclient.Pool
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test
import org.testcontainers.oracle.OracleContainer

import scala.jdk.CollectionConverters.*
import scala.util.Using

class BookCatalogTest:

  @Test
  def findsATitleThroughTheVertxOracleClient(): Unit =
    Using.Manager { use =>
      val oracle = use(OracleContainer("gvenzl/oracle-free:23.26.1-faststart"))
      oracle.start()
      val context = use(ApplicationContext.run(Map[String, AnyRef](
        "vertx.oracle.client.host" -> oracle.getHost,
        "vertx.oracle.client.port" -> oracle.getOraclePort,
        "vertx.oracle.client.service-name" -> oracle.getDatabaseName,
        "vertx.oracle.client.user" -> oracle.getUsername,
        "vertx.oracle.client.password" -> oracle.getPassword
      ).asJava))
      val pool = context.getBean(classOf[Pool])
      pool.query("CREATE TABLE book (id NUMBER PRIMARY KEY, title VARCHAR2(100))").execute()
        .compose(_ => pool.query("INSERT INTO book VALUES (1, 'The Stand')").execute())
        .toCompletionStage.toCompletableFuture.get()

      assertEquals("The Stand", context.getBean(classOf[BookCatalog]).findTitle(1).toCompletableFuture.get())
    }.get
