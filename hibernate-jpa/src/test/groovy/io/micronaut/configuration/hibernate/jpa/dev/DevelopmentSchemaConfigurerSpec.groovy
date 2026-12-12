package io.micronaut.configuration.hibernate.jpa.dev

import io.micronaut.configuration.hibernate.jpa.JpaConfiguration
import io.micronaut.context.ApplicationContext
import io.micronaut.context.BeanProvider
import io.micronaut.core.order.Ordered
import io.micronaut.jdbc.DataSourceResolver
import org.hibernate.boot.registry.StandardServiceRegistryBuilder
import org.hibernate.tool.schema.Action
import spock.lang.AutoCleanup
import spock.lang.Shared
import spock.lang.Specification

import javax.sql.DataSource

class DevelopmentSchemaConfigurerSpec extends Specification {

    @Shared
    @AutoCleanup
    ApplicationContext context = ApplicationContext.run()

    void "the first session factory on a data source generates the schema as configured, the next updates it"() {
        given:
        DataSource dataSource = Stub(DataSource)
        def configurer = new DevelopmentSchemaConfigurer(provider(dataSource), null)
        def jpa = new JpaConfiguration("default", context, null)

        when: "the first session factory is built on the data source"
        def first = builder(
            "hibernate.hbm2ddl.auto": "update",
            "hibernate.hbm2ddl.auto.orm": "create")
        configurer.configure(jpa, first)

        then:
        first.settings["hibernate.hbm2ddl.auto"] == "update"
        first.settings["hibernate.hbm2ddl.auto.orm"] == "create"

        when: "another is built on it after a restart, with create in the settings a supplier merged"
        def next = builder(
            "hibernate.hbm2ddl.auto": "create",
            "hibernate.hbm2ddl.auto.orm": "create",
            "jakarta.persistence.schema-generation.database.action.orm": "drop-and-create",
            "jakarta.persistence.schema-generation.create-source": "metadata")
        configurer.configure(jpa, next)

        then: "every create action is an update, and nothing else changed"
        next.settings["hibernate.hbm2ddl.auto"] == "update"
        next.settings["hibernate.hbm2ddl.auto.orm"] == "update"
        next.settings["jakarta.persistence.schema-generation.database.action.orm"] == "update"
        next.settings["jakarta.persistence.schema-generation.create-source"] == "metadata"

        when: "and one that does not create"
        def kept = builder("hibernate.hbm2ddl.auto": "create-drop")
        configurer.configure(jpa, kept)

        then:
        kept.settings["hibernate.hbm2ddl.auto"] == "create-drop"
    }

    void "a data source is remembered as the pool the resolver unwraps"() {
        given:
        DataSource pool = Stub(DataSource)
        DataSource proxy = Stub(DataSource)
        DataSourceResolver resolver = new DataSourceResolver() {
            @Override
            DataSource resolve(DataSource dataSource) {
                dataSource.is(proxy) ? pool : dataSource
            }
        }
        def jpa = new JpaConfiguration("default", context, null)

        when:
        new DevelopmentSchemaConfigurer(provider(pool), resolver).configure(jpa, builder("hibernate.hbm2ddl.auto": "create"))
        def next = builder("hibernate.hbm2ddl.auto": "create")
        new DevelopmentSchemaConfigurer(provider(proxy), resolver).configure(jpa, next)

        then:
        next.settings["hibernate.hbm2ddl.auto"] == "update"
    }

    void "a persistence unit without a data source is left as configured"() {
        given:
        def configurer = new DevelopmentSchemaConfigurer(provider(null), null)
        def jpa = new JpaConfiguration("default", context, null)
        def builder = builder("hibernate.hbm2ddl.auto": "create")

        when:
        configurer.configure(jpa, builder)
        configurer.configure(jpa, builder)

        then:
        builder.settings["hibernate.hbm2ddl.auto"] == "create"
    }

    void "it runs after the configurers that apply the settings"() {
        expect:
        new DevelopmentSchemaConfigurer(provider(null), null).order == Ordered.LOWEST_PRECEDENCE
    }

    void "the create actions are found under every key Hibernate reads, qualified by a contributor or not"() {
        expect:
        DevelopmentSchemaConfigurer.createActions(settings).keySet() as List == creates

        where:
        settings                                                                   | creates
        ["hibernate.hbm2ddl.auto": "create"]                                       | ["hibernate.hbm2ddl.auto"]
        ["hibernate.hbm2ddl.auto": Action.CREATE]                                  | ["hibernate.hbm2ddl.auto"]
        ["hibernate.hbm2ddl.auto.orm": "create", "hibernate.hbm2ddl.auto": "none"] | ["hibernate.hbm2ddl.auto.orm"]
        ["jakarta.persistence.schema-generation.database.action": "drop-and-create"] | ["jakarta.persistence.schema-generation.database.action"]
        ["javax.persistence.schema-generation.database.action.orm": "drop-and-create"] | ["javax.persistence.schema-generation.database.action.orm"]
        ["hibernate.hbm2ddl.auto": "create-drop"]                                  | []
        ["hibernate.hbm2ddl.auto": "update"]                                       | []
        ["hibernate.hbm2ddl.auto.": "create"]                                      | []
        ["hibernate.hbm2ddl.autocreate": "create"]                                 | []
        ["hibernate.hbm2ddl.auto": null]                                           | []
        ["hibernate.show_sql": "true"]                                             | []
    }

    void "the warning names the settings to change where they are set"() {
        given:
        ApplicationContext configured = ApplicationContext.run([
            "jpa.default.properties.hibernate.hbm2ddl.auto"    : "update",
            "jpa.default.properties.hibernate.hbm2ddl.auto.orm": "create"])
        def jpa = configured.getBean(JpaConfiguration)

        expect:
        DevelopmentSchemaConfigurer.remedy(jpa, keys) == remedy

        cleanup:
        configured.close()

        where:
        keys                                                         | remedy
        ["hibernate.hbm2ddl.auto.orm"]                               | "set jpa.default.properties.hibernate.hbm2ddl.auto.orm to create-drop (fresh tables on each restart) or update in application-dev.properties."
        ["hibernate.hbm2ddl.auto"]                                   | "change the SettingsSupplier or registry configurer of the application that sets hibernate.hbm2ddl.auto to create-drop or update in development."
        ["hibernate.hbm2ddl.auto", "hibernate.hbm2ddl.auto.orm"]     | "set jpa.default.properties.hibernate.hbm2ddl.auto.orm to create-drop (fresh tables on each restart) or update in application-dev.properties, and change the SettingsSupplier or registry configurer of the application that sets hibernate.hbm2ddl.auto to create-drop or update in development."
    }

    private static BeanProvider<DataSource> provider(DataSource dataSource) {
        [find: { qualifier -> Optional.ofNullable(dataSource) }] as BeanProvider<DataSource>
    }

    private static StandardServiceRegistryBuilder builder(Map<String, Object> settings) {
        def builder = new StandardServiceRegistryBuilder()
        settings.each { key, value -> builder.applySetting(key, value) }
        builder
    }
}
