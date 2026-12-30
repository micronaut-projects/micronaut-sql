package io.micronaut.docs.hibernate.proxies

import io.micronaut.configuration.hibernate.jpa.proxy.IntroducedHibernateProxy
import io.micronaut.test.extensions.junit5.annotation.MicronautTest
import jakarta.inject.Inject
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

import scala.compiletime.uninitialized

@MicronautTest(transactional = false)
class CompileTimeProxiesTest:

  @Inject
  var petRepository: PetRepository = uninitialized

  @Test
  def testOwnerIsACompileTimeProxy(): Unit =
    val pet = petRepository.save("Dino", "Fred")

    assertTrue(petRepository.isOwnerLazilyLoaded(pet.id))
    assertTrue(classOf[IntroducedHibernateProxy].isAssignableFrom(petRepository.ownerClass(pet.id)))
