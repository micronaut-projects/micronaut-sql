package io.micronaut.configuration.hibernate.jpa.dev

import javax.naming.CompositeName
import javax.naming.Context
import javax.naming.NameNotFoundException
import javax.naming.NameParser
import javax.naming.OperationNotSupportedException
import javax.naming.spi.InitialContextFactory
import java.lang.reflect.Proxy
import java.util.concurrent.ConcurrentHashMap

/**
 * A JNDI provider that looks up the objects of {@link #BOUND}.
 */
class SpecJndi implements InitialContextFactory {

    static final Map<String, Object> BOUND = new ConcurrentHashMap<>()

    @Override
    Context getInitialContext(Hashtable<?, ?> environment) {
        (Context) Proxy.newProxyInstance(SpecJndi.classLoader, [Context] as Class[]) { proxy, method, args ->
            switch (method.name) {
                case "lookup":
                    Object bound = BOUND.get(String.valueOf(args[0]))
                    if (bound == null) {
                        throw new NameNotFoundException(String.valueOf(args[0]))
                    }
                    return bound
                case "getNameParser":
                    return { String name -> new CompositeName(name) } as NameParser
                case "close":
                    return null
                case "hashCode":
                    return System.identityHashCode(proxy)
                case "equals":
                    return proxy.is(args[0])
                case "toString":
                    return "SpecJndi"
                default:
                    throw new OperationNotSupportedException(method.name)
            }
        }
    }
}
