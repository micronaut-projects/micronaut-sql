package io.micronaut.docs.hibernate.proxies

import io.micronaut.transaction.annotation.Transactional
import jakarta.inject.Singleton
import jakarta.persistence.EntityManager
import jakarta.persistence.PersistenceContext
import org.hibernate.Hibernate

import scala.compiletime.uninitialized

@Singleton
class PetRepository:

  @PersistenceContext
  var entityManager: EntityManager = uninitialized

  @Transactional
  def save(petName: String, ownerName: String): Pet =
    val owner = Owner()
    owner.name = ownerName
    entityManager.persist(owner)
    val pet = Pet()
    pet.name = petName
    pet.owner = owner
    entityManager.persist(pet)
    pet

  @Transactional(readOnly = true)
  def isOwnerLazilyLoaded(petId: java.lang.Long): Boolean =
    val owner = entityManager.find(classOf[Pet], petId).owner
    val initialized = Hibernate.isInitialized(owner)
    owner.name
    !initialized && Hibernate.isInitialized(owner)

  @Transactional(readOnly = true)
  def ownerClass(petId: java.lang.Long): Class[?] =
    entityManager.find(classOf[Pet], petId).owner.getClass
