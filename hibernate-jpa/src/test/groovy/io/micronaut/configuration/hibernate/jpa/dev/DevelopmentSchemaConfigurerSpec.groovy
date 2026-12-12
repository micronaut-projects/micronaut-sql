package io.micronaut.configuration.hibernate.jpa.dev

import io.micronaut.configuration.hibernate.jpa.JpaConfiguration
import io.micronaut.context.ApplicationContext
import io.micronaut.context.BeanProvider
import io.micronaut.jdbc.DataSourceResolver
import org.hibernate.boot.registry.BootstrapServiceRegistry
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

    void "the data source is the one of the settings, which a configurer may replace with a fresh pool"() {
        given:
        DataSource retained = Stub(DataSource)
        DataSource fresh = Stub(DataSource)
        def configurer = new DevelopmentSchemaConfigurer(provider(retained), null)
        def jpa = new JpaConfiguration("default", context, null)
        configurer.configure(jpa, builder("hibernate.hbm2ddl.auto": "create", "jakarta.persistence.nonJtaDataSource": retained))

        when: "the next session factory is built on a fresh pool that a configurer set"
        def swapped = builder(
            "hibernate.hbm2ddl.auto": "create",
            "jakarta.persistence.nonJtaDataSource": retained,
            "hibernate.connection.datasource": fresh)
        configurer.configure(jpa, swapped)

        then: "its schema is generated as configured"
        swapped.settings["hibernate.hbm2ddl.auto"] == "create"

        when: "and the next on the retained pool of the bean"
        def next = builder("hibernate.hbm2ddl.auto": "create")
        configurer.configure(jpa, next)

        then:
        next.settings["hibernate.hbm2ddl.auto"] == "update"
    }

    void "a data source looked up in JNDI is the pool bound to the name, which Hibernate reads before another"() {
        given:
        DataSource retained = Stub(DataSource)
        DataSource fresh = Stub(DataSource)
        DataSource rebound = Stub(DataSource)
        SpecJndi.BOUND.put("jdbc/retained", retained)
        def configurer = new DevelopmentSchemaConfigurer(provider(Stub(DataSource)), null)
        def jpa = new JpaConfiguration("default", context, null)

        when: "the first session factory on the named pool"
        def first = jndiBuilder("jdbc/retained")
        configurer.configure(jpa, first)

        then: "Hibernate is given the pool looked up, which a provider may create on each lookup"
        first.settings["hibernate.hbm2ddl.auto"] == "create"
        first.settings["hibernate.connection.datasource"].is(retained)

        when: "the next on the same name, with a fresh pool under the key of the specification"
        def next = jndiBuilder("jdbc/retained", "jakarta.persistence.nonJtaDataSource": fresh)
        configurer.configure(jpa, next)

        then: "the named pool is the one Hibernate uses, and it was built on"
        next.settings["hibernate.hbm2ddl.auto"] == "update"

        when: "the name is bound to a fresh pool"
        SpecJndi.BOUND.put("jdbc/retained", rebound)
        def fresher = jndiBuilder("jdbc/retained")
        configurer.configure(jpa, fresher)

        then: "its schema is generated as configured"
        fresher.settings["hibernate.hbm2ddl.auto"] == "create"

        when: "a name bound to nothing, which Hibernate fails on"
        def unbound = jndiBuilder("jdbc/unbound")
        configurer.configure(jpa, unbound)

        then: "is left as configured"
        unbound.settings["hibernate.hbm2ddl.auto"] == "create"
        unbound.settings["hibernate.connection.datasource"] == "jdbc/unbound"

        cleanup:
        SpecJndi.BOUND.clear()
    }

    void "a name is looked up when the builder has a bootstrap registry of another kind"() {
        given:
        DataSource retained = Stub(DataSource)
        SpecJndi.BOUND.put("jdbc/custom", retained)
        def configurer = new DevelopmentSchemaConfigurer(provider(Stub(DataSource)), null)
        def jpa = new JpaConfiguration("default", context, null)
        BootstrapServiceRegistry custom = Stub(BootstrapServiceRegistry)

        when:
        def builder = new StandardServiceRegistryBuilder(custom)
        builder.applySetting("hibernate.jndi.class", SpecJndi.name)
        builder.applySetting("hibernate.connection.datasource", "jdbc/custom")
        configurer.configure(jpa, builder)

        then:
        builder.settings["hibernate.connection.datasource"].is(retained)

        cleanup:
        SpecJndi.BOUND.clear()
    }

    private static StandardServiceRegistryBuilder jndiBuilder(Map<String, Object> more = [:], String name) {
        builder([
            "hibernate.hbm2ddl.auto"        : "create",
            "hibernate.jndi.class"          : SpecJndi.name,
            "hibernate.connection.datasource": name] + more)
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

    void "a create that another setting overrides is left alone, without a warning"() {
        given:
        DataSource dataSource = Stub(DataSource)
        def configurer = new DevelopmentSchemaConfigurer(provider(dataSource), null)
        def jpa = new JpaConfiguration("default", context, null)
        configurer.configure(jpa, builder("hibernate.hbm2ddl.auto": "create"))

        when: "the database action of the specification is none"
        def next = builder(
            "jakarta.persistence.schema-generation.database.action": "none",
            "hibernate.hbm2ddl.auto": "create")
        configurer.configure(jpa, next)

        then:
        next.settings["hibernate.hbm2ddl.auto"] == "create"
        next.settings["jakarta.persistence.schema-generation.database.action"] == "none"
    }

    void "the schema is created when Hibernate's database action of the unit or of a contributor is create"() {
        expect:
        DevelopmentSchemaConfigurer.createsSchema(settings) == creates

        where:
        settings                                                                                              | creates
        ["hibernate.hbm2ddl.auto": "create"]                                                                  | true
        ["hibernate.hbm2ddl.auto": "update", "hibernate.hbm2ddl.auto.orm": "create"]                          | true
        ["hibernate.hbm2ddl.auto": "create", "hibernate.hbm2ddl.auto.orm": "none"]                            | true
        ["hibernate.hbm2ddl.auto": "create", "jakarta.persistence.schema-generation.scripts.action": "create",
         "hibernate.hbm2ddl.auto.orm": "none", "jakarta.persistence.schema-generation.scripts.action.custom": "none"] | true
        ["jakarta.persistence.schema-generation.database.action": "drop-and-create"]                          | true
        ["jakarta.persistence.schema-generation.database.action": "none", "hibernate.hbm2ddl.auto": "create"] | false
        ["hibernate.hbm2ddl.auto": "create-drop"]                                                             | false
        ["hibernate.hbm2ddl.auto": "update"]                                                                  | false
        [:]                                                                                                   | false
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
