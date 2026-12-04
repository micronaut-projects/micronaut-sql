/*
 * Copyright 2017-2021 original authors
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
package io.micronaut.configuration.jdbc.ucp;

import io.micronaut.context.annotation.Requires;
import io.micronaut.context.event.BeanCreatedEvent;
import io.micronaut.context.event.BeanCreatedEventListener;
import io.micronaut.context.exceptions.ConfigurationException;
import io.micronaut.core.annotation.Internal;
import io.micronaut.core.annotation.Nullable;
import io.micronaut.core.order.Ordered;
import io.micronaut.core.util.StringUtils;
import io.micronaut.jdbc.DataSourceResolver;
import jakarta.inject.Singleton;
import oracle.ucp.UniversalConnectionPool;
import oracle.ucp.UniversalConnectionPoolAdapter;
import oracle.ucp.UniversalConnectionPoolException;
import oracle.ucp.UniversalConnectionPoolLifeCycleState;
import oracle.ucp.admin.UniversalConnectionPoolManager;
import oracle.ucp.jdbc.PoolDataSource;
import oracle.ucp.jdbc.PoolDataSourceImpl;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.sql.DataSource;
import java.sql.SQLException;
import java.util.Arrays;


/**
 * {@link BeanCreatedEventListener} that starts the pool of each {@link PoolDataSource} when the data source is created,
 * registered with the {@link UniversalConnectionPoolManager}.
 *
 * @author Pavol Gressa
 * @since 4.0.3
 */
@Singleton
@Requires(classes = PoolDataSource.class)
@Requires(property = "ucp-manager.enabled", notEquals = StringUtils.FALSE, defaultValue = StringUtils.TRUE)
@Internal
public class ConnectionPoolManagerListener implements BeanCreatedEventListener<DataSource>, Ordered {
    private static final int POSITION = Ordered.LOWEST_PRECEDENCE;
    private static final Logger LOG = LoggerFactory.getLogger(ConnectionPoolManagerListener.class);

    private final UniversalConnectionPoolManager connectionPoolManager;

    private final DataSourceResolver dataSourceResolver;

    public ConnectionPoolManagerListener(UniversalConnectionPoolManager connectionPoolManager,
                                         @Nullable DataSourceResolver dataSourceResolver) {
        this.connectionPoolManager = connectionPoolManager;
        this.dataSourceResolver = dataSourceResolver == null ? DataSourceResolver.DEFAULT : dataSourceResolver;
    }

    @Override
    public DataSource onCreated(BeanCreatedEvent<DataSource> event) {
        final DataSource dataSource = dataSourceResolver.resolve(event.getBean());

        if (dataSource instanceof PoolDataSource poolDataSource) {
            createAndStartConnectionPool(poolDataSource);
        } else {
            try {
                if (dataSource.isWrapperFor(PoolDataSource.class)) {
                    createAndStartConnectionPool(dataSource.unwrap(PoolDataSource.class));
                }
            } catch (SQLException e) {
                throw new ConfigurationException(String.format("Failed to unwrap PoolDataSource from DataSource bean: %s", event.getBeanIdentifier()), e);
            }
        }

        return event.getBean();
    }

    private void createAndStartConnectionPool(PoolDataSource poolDataSource) {
        final String poolName = poolDataSource.getConnectionPoolName();
        if (poolDataSource instanceof PoolDataSourceImpl poolDataSourceImpl) {
            startPool(poolDataSourceImpl, poolName);
            return;
        }
        try {
            UniversalConnectionPoolLifeCycleState managed = managedState(poolDataSource, poolName);
            if (managed == UniversalConnectionPoolLifeCycleState.LIFE_CYCLE_RUNNING) {
                // a pool retained by development mode across a restart, which an earlier context started
                if (LOG.isDebugEnabled()) {
                    LOG.debug("Connection pool named: {} is already managed and running", poolName);
                }
                return;
            }
            if (managed == null) {
                if (LOG.isDebugEnabled()) {
                    LOG.debug("Creating connection pool named: {}", poolName);
                }
                connectionPoolManager.createConnectionPool((UniversalConnectionPoolAdapter) poolDataSource);
            }

            if (LOG.isDebugEnabled()) {
                LOG.debug("Starting connection pool named: {}", poolName);
            }
            connectionPoolManager.startConnectionPool(poolName);
            if (LOG.isInfoEnabled()) {
                LOG.info("Connection pool named: {} started", poolName);
            }

        } catch (UniversalConnectionPoolException e) {
            throw new ConfigurationException(String.format("Failed to start connection pool named: %s", poolName), e);
        }
    }

    /**
     * The state of the pool of the data source, if the data source has its pool and the manager manages a pool of its
     * name: the data source was created and started by this listener in an earlier context, and is retained by
     * development mode across a restart. Creating it again would fail, or destroy the pool when
     * {@code oracle.ucp.destroyOnReload} is set, but a pool that stopped is started again.
     *
     * @return The state of the managed pool, or null if the manager does not manage the pool of the data source
     */
    private @Nullable UniversalConnectionPoolLifeCycleState managedState(PoolDataSource poolDataSource, String poolName) throws UniversalConnectionPoolException {
        if (poolDataSource.getStatistics() == null
            || !Arrays.asList(connectionPoolManager.getConnectionPoolNames()).contains(poolName)) {
            return null;
        }
        UniversalConnectionPool pool = connectionPoolManager.getConnectionPool(poolName);
        return pool == null ? null : pool.getLifeCycleState();
    }

    private static void startPool(PoolDataSourceImpl poolDataSource, String poolName) {
        // startPool() is what every getConnection() runs before it borrows a connection. Holding the data source's
        // own lock, it creates the pool and registers it with the manager unless that already happened, then starts
        // it unless it already started. So a Liquibase or Flyway migration that took a connection before this
        // listener, on this thread or another, does not make it fail, while a pool that cannot start, or a pool name
        // that another data source already uses, still does.
        try {
            if (LOG.isDebugEnabled()) {
                LOG.debug("Starting connection pool named: {}", poolName);
            }
            poolDataSource.startPool();
            if (LOG.isInfoEnabled()) {
                LOG.info("Connection pool named: {} started", poolName);
            }
        } catch (SQLException e) {
            throw new ConfigurationException(String.format("Failed to start connection pool named: %s", poolName), e);
        }
    }

    @Override
    public int getOrder() {
        return POSITION;
    }
}
