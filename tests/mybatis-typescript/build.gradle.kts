plugins {
    `java-library`
    id("io.micronaut.build.internal.typescript")
}
dependencies {
    typescriptCompiler(projects.micronautMybatisProcessor)
    testImplementation("io.micronaut:micronaut-context-typescript")
    testImplementation(projects.micronautMybatis)
    testImplementation(projects.micronautJdbcHikari)
    testImplementation(mnTest.micronaut.test.junit5)
    testImplementation(mnTest.junit.platform.launcher)
    testRuntimeOnly(libs.managed.h2)
    testRuntimeOnly(mnTest.junit.jupiter.engine)
    testRuntimeOnly(mnLogging.logback.classic)
}
tasks.withType<Test>().configureEach {
    useJUnitPlatform()
}
