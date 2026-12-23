plugins {
    id("io.micronaut.build.internal.sql-scala")
}
dependencies {
    testImplementation(projects.micronautJdbcUcp)
    testImplementation(mnTest.micronaut.test.junit5)
    testImplementation(mnTest.junit.platform.launcher)
    testRuntimeOnly(libs.managed.h2)
    testRuntimeOnly(mnTest.junit.jupiter.engine)
}
