plugins {
    id("io.micronaut.build.internal.sql-scala")
}
dependencies {
    testCompileOnly(projects.micronautMybatisProcessor)
    testCompileOnly(mnSerde.micronaut.serde.processor)
    testCompileOnly(mnValidation.micronaut.validation.processor)
    testImplementation(mnSerde.micronaut.serde.jackson)
    testImplementation(mnValidation.micronaut.validation)
    testImplementation(projects.micronautMybatis)
    testImplementation(projects.micronautJdbcHikari)
    testRuntimeOnly(libs.managed.h2)
    testImplementation(mn.micronaut.http.client)
    testImplementation(mn.micronaut.http.server.netty)
    testImplementation(mnTest.micronaut.test.junit5)
    testRuntimeOnly(mnTest.junit.jupiter.engine)
    testImplementation(mnTest.junit.platform.launcher)
}
