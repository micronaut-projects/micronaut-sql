package example.micronaut

// tag::imports[]
import io.micronaut.configuration.jdbc.ucp.PoolDataSourceCustomizer
import jakarta.inject.Singleton
import oracle.ucp.ConnectionCreationInformation
import oracle.ucp.jdbc.PoolDataSource

import java.util.concurrent.atomic.AtomicInteger
// end::imports[]

// tag::clazz[]
@Singleton
class ConnectionCreationCounter extends PoolDataSourceCustomizer:

  private val created = AtomicInteger()

  override def customize(dataSourceName: String, pool: PoolDataSource): Unit = // <1>
    if dataSourceName == "default" then
      pool.registerConnectionCreationConsumer(onCreated(_)) // <2>

  private def onCreated(info: ConnectionCreationInformation): Unit =
    if info.getStatus == ConnectionCreationInformation.Status.SUCCESS then
      created.incrementAndGet()

  def getCreated: Int = created.get()
// end::clazz[]
