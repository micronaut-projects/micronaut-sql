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
package io.micronaut.configuration.jdbc.ucp

import spock.lang.Specification

import java.lang.ref.WeakReference

class PoolTypeConfigurationSpec extends Specification {

    void "the pool type settings do not keep the class loader of the context that created them"() {
        given:
        PoolTypeConfiguration configuration = new PoolTypeConfiguration()
        WeakReference<ClassLoader> loader = useThrowawayLoader(configuration)

        when: 'nothing else holds the loader, as nothing does once a development generation is retired'
        for (int i = 0; i < 100 && loader.get() != null; i++) {
            System.gc()
            Thread.sleep(20)
        }

        then:
        loader.get() == null
        configuration.classLoader().is(PoolTypeConfiguration.classLoader)
    }

    private static WeakReference<ClassLoader> useThrowawayLoader(PoolTypeConfiguration configuration) {
        ClassLoader loader = new URLClassLoader(new URL[0], (ClassLoader) null)
        configuration.useEnvironmentSettings(loader, true)
        assert configuration.classLoader().is(loader)
        return new WeakReference<>(loader)
    }
}
