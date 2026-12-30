package io.micronaut.docs.jdbc.multiple

// tag::imports[]
import io.micronaut.transaction.annotation.Transactional
import jakarta.inject.Inject
import jakarta.inject.Named
import jakarta.inject.Singleton

import javax.sql.DataSource
import scala.compiletime.uninitialized
import scala.util.Using
// end::imports[]

// tag::clazz[]
@Singleton
class InventoryService:

  @Inject
  var dataSource: DataSource = uninitialized // <1>

  @Inject
  @Named("warehouse")
  var warehouseDataSource: DataSource = uninitialized // <2>

  @Transactional // <3>
  def defaultUrl(): String = url(dataSource)

  @Transactional("warehouse") // <4>
  def warehouseUrl(): String = url(warehouseDataSource)

  private def url(dataSource: DataSource): String =
    Using.resource(dataSource.getConnection)(_.getMetaData.getURL)
// end::clazz[]
