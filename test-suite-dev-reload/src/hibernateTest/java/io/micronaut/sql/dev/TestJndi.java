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
package io.micronaut.sql.dev;

import javax.naming.CompositeName;
import javax.naming.Context;
import javax.naming.NameNotFoundException;
import javax.naming.NameParser;
import javax.naming.OperationNotSupportedException;
import javax.naming.spi.InitialContextFactory;
import java.lang.reflect.Proxy;
import java.util.Hashtable;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A JNDI provider of the test classpath, which outlives the generations, as the one of an application server does:
 * it looks up the data sources that are bound in {@link #BOUND}.
 */
public final class TestJndi implements InitialContextFactory {

    /**
     * The objects bound, by name.
     */
    public static final Map<String, Object> BOUND = new ConcurrentHashMap<>();

    @Override
    public Context getInitialContext(Hashtable<?, ?> environment) {
        return (Context) Proxy.newProxyInstance(TestJndi.class.getClassLoader(), new Class<?>[] {Context.class}, (proxy, method, args) -> {
            switch (method.getName()) {
                case "lookup" -> {
                    Object bound = BOUND.get(String.valueOf(args[0]));
                    if (bound == null) {
                        throw new NameNotFoundException(String.valueOf(args[0]));
                    }
                    return bound;
                }
                case "getNameParser" -> {
                    return (NameParser) CompositeName::new;
                }
                case "close" -> {
                    return null;
                }
                case "toString" -> {
                    return "TestJndi";
                }
                case "hashCode" -> {
                    return System.identityHashCode(proxy);
                }
                case "equals" -> {
                    return proxy == args[0];
                }
                default -> throw new OperationNotSupportedException(method.getName());
            }
        });
    }
}
