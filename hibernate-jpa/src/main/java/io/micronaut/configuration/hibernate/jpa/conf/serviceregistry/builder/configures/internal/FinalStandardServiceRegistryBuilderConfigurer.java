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
package io.micronaut.configuration.hibernate.jpa.conf.serviceregistry.builder.configures.internal;

import io.micronaut.configuration.hibernate.jpa.JpaConfiguration;
import io.micronaut.configuration.hibernate.jpa.conf.serviceregistry.builder.configures.StandardServiceRegistryBuilderConfigurer;
import io.micronaut.core.annotation.Internal;
import org.hibernate.boot.registry.StandardServiceRegistryBuilder;

/**
 * Configures the {@link StandardServiceRegistryBuilder} after every {@link StandardServiceRegistryBuilderConfigurer},
 * those of the application included, just before the registry is built, so that it sees the settings as Hibernate
 * will.
 *
 * @author graemerocher
 * @since 7.3.0
 */
@Internal
public interface FinalStandardServiceRegistryBuilderConfigurer {

    /**
     * Configures the builder, after every {@link StandardServiceRegistryBuilderConfigurer}.
     *
     * @param jpaConfiguration The JPA configuration
     * @param standardServiceRegistryBuilder The builder
     */
    void configure(JpaConfiguration jpaConfiguration, StandardServiceRegistryBuilder standardServiceRegistryBuilder);
}
