package io.micronaut.docs.hibernate.entityscan

// tag::imports[]
import io.micronaut.core.annotation.Introspected
import jakarta.persistence.Entity
// end::imports[]

// tag::clazz[]
@Introspected(packages = Array("io.micronaut.docs.hibernate.entityscan.external"), includedAnnotations = Array(classOf[Entity])) // <1>
class Application
// end::clazz[]
