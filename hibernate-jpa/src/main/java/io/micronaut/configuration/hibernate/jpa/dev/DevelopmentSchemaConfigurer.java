/*
 * Copyright 2017-2026 original authors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.micronaut.configuration.hibernate.jpa.dev;

import io.micronaut.configuration.hibernate.jpa.JpaConfiguration;
import io.micronaut.configuration.hibernate.jpa.conf.serviceregistry.builder.configures.internal.FinalStandardServiceRegistryBuilderConfigurer;
import io.micronaut.context.BeanProvider;
import io.micronaut.context.annotation.Any;
import io.micronaut.context.annotation.Prototype;
import io.micronaut.context.annotation.Requires;
import io.micronaut.context.env.DevelopmentActive;
import io.micronaut.core.annotation.Internal;
import io.micronaut.inject.qualifiers.Qualifiers;
import io.micronaut.jdbc.DataSourceResolver;
import org.hibernate.boot.registry.StandardServiceRegistryBuilder;
import org.hibernate.cfg.EnvironmentSettings;
import org.hibernate.cfg.JdbcSettings;
import org.hibernate.cfg.SchemaToolingSettings;
import org.hibernate.engine.jndi.internal.JndiServiceInitiator;
import org.hibernate.service.Service;
import org.hibernate.service.ServiceRegistry;
import org.hibernate.service.spi.ServiceBinding;
import org.hibernate.service.spi.ServiceRegistryImplementor;
import org.hibernate.tool.schema.Action;
import org.hibernate.tool.schema.spi.SchemaManagementToolCoordinator;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.sql.DataSource;
import java.lang.ref.WeakReference;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Keeps Hibernate's {@code create} schema generation from dropping the tables of a data source that a development
 * restart retained. It exists only in development mode, so nothing of it is on the path of a production session
 * factory.
 *
 * <p>The connection pools are retained across a development restart, and with them an in-memory database, while
 * each generation builds a session factory of its own. {@code create}, the {@code drop-and-create} of the
 * Jakarta Persistence specification, drops the tables and creates them again as each session factory starts, so
 * each restart would silently delete the rows. The first session factory built on a data source generates the
 * schema as configured, as the application does when it starts; one built on a data source that an earlier
 * generation used instead updates the schema, which creates the missing tables and columns and drops nothing,
 * and a warning recommends {@code create-drop} or {@code update} for the {@code dev} environment.</p>
 *
 * <p>It runs after every configurer of the registry, those of the application included, just before the registry is
 * built, on the settings they merged, those of the {@code SettingsSupplier} beans included. When Hibernate would
 * create the schema of the persistence unit or of a single schema contributor, as {@code hibernate.hbm2ddl.auto.orm}
 * has it do, it replaces every database action that is {@code create}; when none would, it changes nothing, so that
 * a {@code create} that another setting overrides, as {@code none} of the specification does, is left alone.</p>
 *
 * <p>It remembers the data sources weakly and by identity, and nothing else: the pools are of the classes that
 * outlive each generation, and one the runtime closes and releases is forgotten. A data source that Hibernate looks
 * up in JNDI is remembered by its name, and by the pool a lookup of Hibernate's default JNDI service finds, if any: the
 * JNDI service that Hibernate will use, which an application may register, is not known before the registry is built.
 * It is the same data source when either was seen: a name bound to a fresh pool since has its schema updated, which
 * creates the tables it lacks.</p>
 *
 * @author graemerocher
 * @since 7.3.0
 */
@Internal
@Prototype
@DevelopmentActive
@Requires(classes = {DataSource.class, DataSourceResolver.class})
final class DevelopmentSchemaConfigurer implements FinalStandardServiceRegistryBuilderConfigurer {

    private static final Logger LOG = LoggerFactory.getLogger(DevelopmentSchemaConfigurer.class);

    /**
     * The data sources that a session factory of this process was built on. A development runtime runs one
     * application per process, so a data source seen again is one a restart retained.
     */
    private static final List<WeakReference<DataSource>> BUILT_ON = new ArrayList<>();

    /**
     * The JNDI names of the data sources that a session factory of this process was built on, each a digest with the
     * persistence unit and the JNDI settings that it was looked up with. Guarded by {@link #BUILT_ON}.
     */
    private static final Set<String> BUILT_ON_NAMES = new HashSet<>();

    /**
     * The schema contributor of the entities, which Hibernate names when no other is.
     */
    private static final String ORM_CONTRIBUTOR = "orm";

    /**
     * A schema contributor that no setting names, as one of the metadata may be: it has the action of the persistence
     * unit.
     */
    private static final String UNNAMED_CONTRIBUTOR = " unnamed ";

    /**
     * The settings of the database action of the specification, which Hibernate reads before
     * {@code hibernate.hbm2ddl.auto}.
     */
    private static final String[] JPA_ACTIONS = {
        SchemaToolingSettings.JAKARTA_HBM2DDL_DATABASE_ACTION,
        SchemaToolingSettings.HBM2DDL_DATABASE_ACTION
    };

    /**
     * Every setting that may be qualified by the name of a schema contributor, and so names one: those of the database
     * action and those of the script action, which decide together what Hibernate does to the database.
     */
    private static final String[] CONTRIBUTOR_SETTINGS = {
        SchemaToolingSettings.JAKARTA_HBM2DDL_DATABASE_ACTION,
        SchemaToolingSettings.HBM2DDL_DATABASE_ACTION,
        SchemaToolingSettings.HBM2DDL_AUTO,
        SchemaToolingSettings.JAKARTA_HBM2DDL_SCRIPTS_ACTION,
        SchemaToolingSettings.HBM2DDL_SCRIPTS_ACTION
    };

    /**
     * The settings that give Hibernate its data source, the one its connection provider reads first.
     */
    private static final String[] DATA_SOURCE_SETTINGS = {
        JdbcSettings.DATASOURCE,
        JdbcSettings.JAKARTA_NON_JTA_DATASOURCE,
        JdbcSettings.JPA_NON_JTA_DATASOURCE,
        JdbcSettings.JAKARTA_JTA_DATASOURCE,
        JdbcSettings.JPA_JTA_DATASOURCE
    };

    private final BeanProvider<DataSource> dataSourceBeanProvider;
    private final @Nullable DataSourceResolver dataSourceResolver;

    DevelopmentSchemaConfigurer(@Any BeanProvider<DataSource> dataSourceBeanProvider, @Nullable DataSourceResolver dataSourceResolver) {
        this.dataSourceBeanProvider = dataSourceBeanProvider;
        this.dataSourceResolver = dataSourceResolver;
    }

    @Override
    public void configure(JpaConfiguration jpaConfiguration, StandardServiceRegistryBuilder standardServiceRegistryBuilder) {
        Map<String, Object> settings = standardServiceRegistryBuilder.getSettings();
        List<Object> identities = identities(jpaConfiguration, standardServiceRegistryBuilder);
        if (identities.isEmpty()) {
            return;
        }
        boolean first = true;
        synchronized (BUILT_ON) {
            // every identity is remembered, whether or not another was seen, at once
            for (Object identity : identities) {
                first &= identity instanceof String name ? rememberName(name) : remember((DataSource) identity);
            }
        }
        if (first) {
            // the first session factory on this data source: the schema is generated as configured
            return;
        }
        if (!createsSchema(settings)) {
            return;
        }
        Map<String, Object> creates = createActions(settings);
        if (LOG.isWarnEnabled()) {
            LOG.warn("""
                {} would drop and recreate the tables of persistence unit [{}] as each session factory starts, but \
                development mode retained its data source across this restart: each of these settings is update \
                instead, which drops no table and keeps the rows. To choose, {}""",
                creates, jpaConfiguration.getName(), remedy(jpaConfiguration, creates.keySet()));
        }
        for (String key : creates.keySet()) {
            // Hibernate reads its own action names under the keys of the specification too
            standardServiceRegistryBuilder.applySetting(key, Action.UPDATE.getExternalHbm2ddlName());
        }
    }

    /**
     * What identifies the data source the session factory is built on: the one of the setting Hibernate reads first, as
     * an application's configurer may replace it, which is a pool or the JNDI name of one, or the bean of the
     * persistence unit's name. A JNDI name is identified by itself and by the pool that Hibernate's default JNDI
     * service finds for it, if any.
     *
     * @param jpaConfiguration The configuration of the persistence unit
     * @param builder The builder of the registry
     * @return The pools, resolved, and names, none when there is no data source
     */
    private List<Object> identities(JpaConfiguration jpaConfiguration, StandardServiceRegistryBuilder builder) {
        Map<String, Object> settings = builder.getSettings();
        List<Object> identities = new ArrayList<>(2);
        for (String key : DATA_SOURCE_SETTINGS) {
            Object value = settings.get(key);
            if (value instanceof DataSource dataSource) {
                identities.add(resolve(dataSource));
                return identities;
            }
            if (value instanceof String name && !name.isBlank()) {
                identities.add(nameIdentity(jpaConfiguration.getName(), settings, name));
                DataSource dataSource = lookup(name, builder);
                if (dataSource != null) {
                    identities.add(resolve(dataSource));
                }
                return identities;
            }
        }
        dataSourceBeanProvider.find(Qualifiers.byName(jpaConfiguration.getName())).ifPresent(dataSource -> identities.add(resolve(dataSource)));
        return identities;
    }

    /**
     * Identifies a JNDI name in the context it is looked up in: the persistence unit and every JNDI setting, which
     * Hibernate gives the initial context. Only a digest is kept, as the settings may hold credentials.
     *
     * @param unit The name of the persistence unit
     * @param settings The settings of the registry
     * @param name The JNDI name
     * @return The identity
     */
    static String nameIdentity(String unit, Map<String, Object> settings, String name) {
        MessageDigest digest;
        try {
            digest = MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 is not available", e);
        }
        update(digest, unit);
        Map<String, String> jndi = new TreeMap<>();
        settings.forEach((key, value) -> {
            if (key.startsWith(EnvironmentSettings.JNDI_PREFIX)) {
                jndi.put(key, String.valueOf(value));
            }
        });
        jndi.forEach((key, value) -> {
            update(digest, key);
            update(digest, value);
        });
        update(digest, name);
        return HexFormat.of().formatHex(digest.digest());
    }

    /**
     * Adds a text to a digest, preceded by its length, so that no two sequences of texts digest the same bytes.
     */
    private static void update(MessageDigest digest, String text) {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        digest.update(ByteBuffer.allocate(Integer.BYTES).putInt(bytes.length).array());
        digest.update(bytes);
    }

    private DataSource resolve(DataSource dataSource) {
        return dataSourceResolver != null ? dataSourceResolver.resolve(dataSource) : dataSource;
    }

    /**
     * Whether Hibernate creates the schema, dropping it first, of a schema contributor, as Hibernate reads the settings:
     * of the entities, of one that the settings name, or of any other, which has the action of the persistence unit.
     *
     * @param settings The settings of the registry
     * @return True when the database action of one is {@code create}
     */
    static boolean createsSchema(Map<String, Object> settings) {
        Set<String> contributors = new HashSet<>();
        contributors.add(ORM_CONTRIBUTOR);
        contributors.add(UNNAMED_CONTRIBUTOR);
        for (String key : settings.keySet()) {
            for (String setting : CONTRIBUTOR_SETTINGS) {
                if (isQualifiedActionKey(key, setting)) {
                    contributors.add(key.substring(setting.length() + 1));
                }
            }
        }
        return SchemaManagementToolCoordinator.ActionGrouping.interpret(contributors, settings).stream()
            .anyMatch(grouping -> grouping.databaseAction() == Action.CREATE);
    }

    /**
     * What to change to choose the schema generation: each setting of the configuration that is {@code create}, in
     * {@code application-dev.properties}, and the code of the application that sets the others.
     *
     * @param jpaConfiguration The configuration of the persistence unit
     * @param keys The settings that are {@code create}
     * @return The advice
     */
    static String remedy(JpaConfiguration jpaConfiguration, Collection<String> keys) {
        Map<String, Object> configured = jpaConfiguration.getProperties();
        List<String> properties = new ArrayList<>();
        List<String> others = new ArrayList<>();
        for (String key : keys) {
            if (configured.get(key) != null && isCreate(key, configured.get(key))) {
                properties.add("jpa." + jpaConfiguration.getName() + ".properties." + key);
            } else {
                others.add(key);
            }
        }
        StringBuilder remedy = new StringBuilder();
        if (!properties.isEmpty()) {
            remedy.append("set ").append(String.join(", ", properties))
                .append(" to create-drop (fresh tables on each restart) or update in application-dev.properties");
        }
        if (!others.isEmpty()) {
            if (!remedy.isEmpty()) {
                remedy.append(", and ");
            }
            remedy.append("change the SettingsSupplier or registry configurer of the application that sets ")
                .append(String.join(", ", others)).append(" to create-drop or update in development");
        }
        return remedy.append('.').toString();
    }

    /**
     * Looks a data source up in JNDI, as Hibernate's default JNDI service does, with the JNDI settings of the registry.
     *
     * @param name The JNDI name, as Hibernate looks it up
     * @param builder The builder of the registry
     * @return The data source bound to the name, or null when the default JNDI service finds none
     */
    private static @Nullable DataSource lookup(String name, StandardServiceRegistryBuilder builder) {
        // the JNDI service ignores the registry it is given, but needs one: the builder's own, or one that does nothing
        // when an application gave the builder a bootstrap registry of its own kind
        if (builder.getBootstrapServiceRegistry() instanceof ServiceRegistryImplementor own) {
            return lookup(name, builder.getSettings(), own);
        }
        try (UnusedServiceRegistry unused = new UnusedServiceRegistry()) {
            return lookup(name, builder.getSettings(), unused);
        }
    }

    private static @Nullable DataSource lookup(String name, Map<String, Object> settings, ServiceRegistryImplementor registry) {
        try {
            // the service Hibernate builds from the same settings
            Object located = JndiServiceInitiator.INSTANCE.initiateService(settings, registry).locate(name);
            return located instanceof DataSource dataSource ? dataSource : null;
        } catch (RuntimeException e) {
            LOG.debug("Cannot look up the data source [{}] in JNDI", name, e);
            return null;
        }
    }

    /**
     * Remembers the JNDI name of a data source.
     *
     * @param name The name, as Hibernate looks it up, in the JNDI context of its persistence unit
     * @return True when no session factory of this process was built on a data source of the name before
     */
    private static boolean rememberName(String name) {
        synchronized (BUILT_ON) {
            return BUILT_ON_NAMES.add(name);
        }
    }

    /**
     * Remembers a data source, by identity: a pool need not define equality, and one that does may equal another.
     *
     * @param dataSource The data source
     * @return True when no session factory of this process was built on it before
     */
    @SuppressWarnings("ReferenceEquality") // a data source is the same pool by identity
    private static boolean remember(DataSource dataSource) {
        synchronized (BUILT_ON) {
            boolean seen = false;
            for (Iterator<WeakReference<DataSource>> i = BUILT_ON.iterator(); i.hasNext(); ) {
                DataSource remembered = i.next().get();
                if (remembered == null) {
                    i.remove();
                } else if (remembered == dataSource) {
                    seen = true;
                }
            }
            if (!seen) {
                BUILT_ON.add(new WeakReference<>(dataSource));
            }
            return !seen;
        }
    }

    /**
     * The settings that have Hibernate drop and recreate the schema on the database as the session factory starts:
     * every database action that is {@code create}, of the persistence unit or of one schema contributor. Replacing
     * them all leaves none that is {@code create}, whichever of them Hibernate reads.
     *
     * @param settings The settings of the registry
     * @return The settings that are {@code create}, by key, in the order of their keys
     */
    static Map<String, Object> createActions(Map<String, Object> settings) {
        Map<String, Object> creates = new TreeMap<>();
        settings.forEach((key, value) -> {
            if (value != null && isCreate(key, value)) {
                creates.put(key, value);
            }
        });
        return creates;
    }

    private static boolean isCreate(String key, Object value) {
        for (String action : JPA_ACTIONS) {
            if (isActionKey(key, action)) {
                return Action.interpretJpaSetting(value) == Action.CREATE;
            }
        }
        return isActionKey(key, SchemaToolingSettings.HBM2DDL_AUTO) && Action.interpretHbm2ddlSetting(value) == Action.CREATE;
    }

    /**
     * @param key The key of a setting
     * @param action The key of a database action
     * @return Whether the setting is that action, of the persistence unit or qualified by a schema contributor
     */
    private static boolean isActionKey(String key, String action) {
        return key.equals(action) || isQualifiedActionKey(key, action);
    }

    private static boolean isQualifiedActionKey(String key, String action) {
        return key.length() > action.length() + 1 && key.startsWith(action) && key.charAt(action.length()) == '.';
    }

    /**
     * A registry that serves nothing, for the JNDI service, which does not use the one it is given.
     */
    private static final class UnusedServiceRegistry implements ServiceRegistryImplementor {

        @Override
        public @Nullable ServiceRegistry getParentServiceRegistry() {
            return null;
        }

        @Override
        public <R extends Service> @Nullable R getService(Class<R> serviceRole) {
            return null;
        }

        @Override
        public <R extends Service> @Nullable ServiceBinding<R> locateServiceBinding(Class<R> serviceRole) {
            return null;
        }

        @Override
        public void close() {
            // nothing to release
        }

        @Override
        public boolean isActive() {
            return true;
        }

        @Override
        public void destroy() {
            // nothing to release
        }

        @Override
        public void registerChild(ServiceRegistryImplementor child) {
            // no child is kept
        }

        @Override
        public void deRegisterChild(ServiceRegistryImplementor child) {
            // no child is kept
        }

        @Override
        public <T extends Service> @Nullable T fromRegistryOrChildren(Class<T> serviceRole) {
            return null;
        }
    }
}
