// tag::imports[]
import { Introspected } from "java:io.micronaut.core.annotation";
import { Entity } from "java:jakarta.persistence";
// end::imports[]

// tag::clazz[]
@Introspected({ packages: "io.micronaut.docs.hibernate.entityscan.external", includedAnnotations: Entity }) // <1>
export class Application {
}
// end::clazz[]
