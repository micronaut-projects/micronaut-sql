/*
 * Copyright 2017-2022 original authors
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
package io.micronaut.configuration.hibernate.jpa.conf;

import io.micronaut.configuration.hibernate.jpa.JpaConfiguration;
import io.micronaut.configuration.hibernate.jpa.conf.serviceregistry.builder.configures.StandardServiceRegistryBuilderConfigurer;
import io.micronaut.configuration.hibernate.jpa.conf.serviceregistry.builder.configures.internal.FinalStandardServiceRegistryBuilderConfigurer;
import io.micronaut.configuration.hibernate.jpa.conf.serviceregistry.builder.supplier.StandardServiceRegistryBuilderCreator;
import io.micronaut.configuration.hibernate.jpa.conf.sessionfactory.configure.SessionFactoryBuilderConfigurer;
import io.micronaut.context.annotation.Bean;
import io.micronaut.context.annotation.Context;
import io.micronaut.context.annotation.EachBean;
import io.micronaut.context.annotation.Factory;
import io.micronaut.context.annotation.Parameter;
import io.micronaut.context.annotation.Requires;
import io.micronaut.context.env.Environment;
import io.micronaut.context.exceptions.DisabledBeanException;
import io.micronaut.core.annotation.Internal;
import org.hibernate.SessionFactory;
import org.hibernate.boot.Metadata;
import org.hibernate.boot.MetadataSources;
import org.hibernate.boot.SessionFactoryBuilder;
import org.hibernate.service.ServiceRegistry;

import java.util.List;

/**
 * Factory that builds {@link SessionFactory} per {@link JpaConfiguration}.
 *
 * Reactive session factory don't have traditional JDBC datasource set.
 *
 * @author Denis Stepanov
 * @since 4.5.0
 */
@Internal
@Requires(missingBeans = SessionFactoryPerDataSourceFactory.class)
@Factory
final class SessionFactoryPerJpaConfigurationFactory extends AbstractHibernateFactory {

    SessionFactoryPerJpaConfigurationFactory(Environment environment,
                                             List<SessionFactoryBuilderConfigurer> configures,
                                             StandardServiceRegistryBuilderCreator serviceRegistryBuilderSupplier,
                                             List<StandardServiceRegistryBuilderConfigurer> standardServiceRegistryBuilderConfigurers,
                                             List<FinalStandardServiceRegistryBuilderConfigurer> finalConfigurers) {
        super(environment, configures, serviceRegistryBuilderSupplier, standardServiceRegistryBuilderConfigurers, finalConfigurers);
    }

    @Override
    @EachBean(JpaConfiguration.class)
    ServiceRegistry buildHibernateStandardServiceRegistry(JpaConfiguration jpaConfiguration) {
        if (!jpaConfiguration.isEnabled()) {
            // No service registry means no SessionFactory is built for this configuration,
            // so Hibernate does not try to connect to its database at startup
            throw new DisabledBeanException("JPA configuration [" + jpaConfiguration.getName() + "] is disabled");
        }
        return super.buildHibernateStandardServiceRegistry(jpaConfiguration);
    }

    @Override
    @EachBean(ServiceRegistry.class)
    MetadataSources buildMetadataSources(ServiceRegistry serviceRegistry) {
        return super.buildMetadataSources(serviceRegistry);
    }

    @Override
    @EachBean(MetadataSources.class)
    Metadata buildMetadata(MetadataSources metadataSources, @Parameter JpaConfiguration jpaConfiguration) {
        return super.buildMetadata(metadataSources, jpaConfiguration);
    }

    @Override
    @EachBean(Metadata.class)
    SessionFactoryBuilder buildHibernateSessionFactoryBuilder(Metadata metadata, @Parameter JpaConfiguration jpaConfiguration) {
        return super.buildHibernateSessionFactoryBuilder(metadata, jpaConfiguration);
    }

    @Bean(preDestroy = "close")
    @Context
    @EachBean(SessionFactoryBuilder.class)
    SessionFactory buildHibernateSessionFactoryBuilder(SessionFactoryBuilder sessionFactoryBuilder) {
        return super.buildHibernateSessionFactory(sessionFactoryBuilder);
    }

}
