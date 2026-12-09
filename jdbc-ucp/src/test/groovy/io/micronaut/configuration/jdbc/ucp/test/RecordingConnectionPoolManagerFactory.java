package io.micronaut.configuration.jdbc.ucp.test;

import io.micronaut.context.annotation.Factory;
import io.micronaut.context.annotation.Replaces;
import io.micronaut.context.annotation.Requires;
import jakarta.inject.Singleton;
import oracle.ucp.UniversalConnectionPoolException;
import oracle.ucp.admin.UniversalConnectionPoolManager;
import oracle.ucp.admin.UniversalConnectionPoolManagerImpl;

import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Proxy;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Replaces the connection pool manager with one that records the calls it delegates to the manager of the JVM.
 */
@Factory
@Requires(property = "spec.name", value = "ReplacedConnectionPoolManager")
public class RecordingConnectionPoolManagerFactory {

    public static final List<String> CALLS = new CopyOnWriteArrayList<>();

    @Singleton
    @Replaces(UniversalConnectionPoolManager.class)
    UniversalConnectionPoolManager recordingConnectionPoolManager() throws UniversalConnectionPoolException {
        UniversalConnectionPoolManager delegate = UniversalConnectionPoolManagerImpl.getUniversalConnectionPoolManager();
        return (UniversalConnectionPoolManager) Proxy.newProxyInstance(
            UniversalConnectionPoolManager.class.getClassLoader(),
            new Class<?>[] {UniversalConnectionPoolManager.class},
            (proxy, method, args) -> {
                CALLS.add(method.getName());
                try {
                    return method.invoke(delegate, args);
                } catch (InvocationTargetException e) {
                    throw e.getCause();
                }
            });
    }
}
