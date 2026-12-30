package io.micronaut.docs.hibernate.entityscan

import io.micronaut.core.beans.BeanIntrospector
import io.micronaut.docs.hibernate.entityscan.external.Product
import io.micronaut.test.extensions.junit5.annotation.MicronautTest
import jakarta.inject.Inject
import org.hibernate.SessionFactory
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

import scala.compiletime.uninitialized

@MicronautTest(transactional = false)
class EntityScanTest:

  @Inject
  var sessionFactory: SessionFactory = uninitialized

  @Test
  def testIntrospectedPackageIsScanned(): Unit =
    assertTrue(BeanIntrospector.SHARED.findIntrospection(classOf[Product]).isPresent)
    assertEquals(classOf[Product], sessionFactory.getMetamodel.entity(classOf[Product]).getJavaType)
