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
package io.micronaut.jdbc;

import io.micronaut.context.ApplicationContext;
import io.micronaut.context.annotation.Context;
import io.micronaut.context.annotation.Requires;
import io.micronaut.context.env.Environment;
import io.micronaut.core.annotation.Internal;
import io.micronaut.core.util.CollectionUtils;
import io.micronaut.core.util.StringUtils;
import io.micronaut.jdbc.BaseDatasourceFactory.DataSourceCredentials;
import io.micronaut.runtime.context.scope.refresh.RefreshEvent;
import io.micronaut.runtime.context.scope.refresh.RefreshEventListener;
import jakarta.inject.Inject;
import org.jspecify.annotations.NonNull;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collection;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Listens for refresh events and propagates the datasource credentials that changed to the pools of the
 * {@link BaseDatasourceFactory datasource factories}.
 * <p>
 * On a refresh event, the configured credentials of each affected datasource (the datasources named by the changed keys,
 * or all of them for {@code new RefreshEvent()}) are compared with the ones last applied to each factory, so only
 * credentials that actually changed are propagated, and a factory that failed to apply a change, while another
 * applied it, receives it again with the next refresh event, as the other one receives a later change back.
 * <p>
 * The credentials the pools are created with are recorded when the refresher is created, at startup together with the
 * datasources. The refresher, not the datasource factories, holds the context: a factory and the pools it created can
 * then outlive the context, as development mode does when it retains the pools across a restart, while each context
 * has a refresher of its own.
 *
 * @since 7.3.0
 */
@Internal
@Context
@Requires(beans = BaseDatasourceFactory.class)
final class DataSourceCredentialsRefresher implements RefreshEventListener {

    /**
     * A regular expression pattern used to match datasource username and password properties. Datasource names
     * can not contain dots, so nested properties such as {@code datasources.default.data-source-properties.password} do not match.
     */
    private static final Pattern DATASOURCE_CREDENTIALS_MATCHER = Pattern.compile(BasicJdbcConfiguration.PREFIX + "\\.([^.]+)\\.(username|password)");

    private static final Logger LOG = LoggerFactory.getLogger(DataSourceCredentialsRefresher.class);

    private static final CredentialsFingerprint NO_CREDENTIALS = new CredentialsFingerprint(null, null);

    /**
     * Recorded for a credential a factory failed to apply: the factory may have set it before it failed, so it
     * matches no configured value and the next refresh event applies the configured one, even the one recorded before.
     * A password digest is Base64 and a username has no NUL character, so neither equals it.
     */
    private static final String UNKNOWN = "\0unknown";

    /**
     * The source of {@code new RefreshEvent()}, which Micronaut compares by identity to detect a full refresh.
     */
    private static final Map<String, Object> ALL_KEYS = new RefreshEvent().getSource();

    private final ApplicationContext applicationContext;

    /**
     * The datasource factories, looked up only once credentials changed, when their pools exist.
     */
    private final Supplier<Collection<BaseDatasourceFactory>> datasourceFactories;

    /**
     * The configured credentials per datasource when the refresher was created, which the pools were created with,
     * and then the ones every factory applied. Passwords are kept only as salted digests.
     */
    private final Map<String, CredentialsFingerprint> knownCredentials = new ConcurrentHashMap<>(2);

    /**
     * The credentials last applied per factory and datasource, where they differ from the {@link #knownCredentials},
     * until every factory applied them. Guarded by {@link #refreshLock}.
     */
    private final Map<BaseDatasourceFactory, Map<String, CredentialsFingerprint>> appliedCredentials = new IdentityHashMap<>(2);

    private final byte[] passwordDigestSalt = new byte[16];

    /**
     * Refresh events are handled one at a time, so the same change is not applied twice by concurrent events.
     */
    private final Object refreshLock = new Object();

    /**
     * @param applicationContext The application context
     */
    @Inject
    DataSourceCredentialsRefresher(ApplicationContext applicationContext) {
        this(applicationContext, () -> applicationContext.getBeansOfType(BaseDatasourceFactory.class));
    }

    /**
     * @param applicationContext The application context
     * @param datasourceFactories The datasource factories to notify of changed credentials
     */
    DataSourceCredentialsRefresher(ApplicationContext applicationContext, Supplier<Collection<BaseDatasourceFactory>> datasourceFactories) {
        this.applicationContext = applicationContext;
        this.datasourceFactories = datasourceFactories;
        new SecureRandom().nextBytes(passwordDigestSalt);
        for (String dataSourceName : getConfiguredDataSourceNames()) {
            knownCredentials.put(dataSourceName, fingerprint(readConfiguredCredentials(dataSourceName)));
        }
    }

    @Override
    public @NonNull Set<String> getObservedConfigurationPrefixes() {
        return Set.of(BasicJdbcConfiguration.PREFIX);
    }

    @Override
    public void onApplicationEvent(RefreshEvent event) {
        Map<String, Object> changes = event.getSource();
        if (CollectionUtils.isEmpty(changes)) {
            return;
        }
        synchronized (refreshLock) {
            if (isFullRefresh(changes)) {
                onFullRefresh();
            } else {
                onRefresh(changes);
            }
        }
    }

    /**
     * Handles a refresh event with the changed keys.
     *
     * @param changes The changed keys
     */
    private void onRefresh(Map<String, Object> changes) {
        // the changed keys select the datasources to check, the values in the event are not used
        Set<String> dataSourceNames = LinkedHashSet.newLinkedHashSet(2);
        for (String property : changes.keySet()) {
            Matcher matcher = DATASOURCE_CREDENTIALS_MATCHER.matcher(property);
            if (matcher.matches()) {
                dataSourceNames.add(matcher.group(1));
            }
        }
        Collection<String> configuredDataSourceNames = getConfiguredDataSourceNames();
        for (String dataSourceName : dataSourceNames) {
            if (configuredDataSourceNames.contains(dataSourceName)) {
                refreshCredentials(dataSourceName);
            } else if (LOG.isDebugEnabled()) {
                LOG.debug("Datasource [{}] is not configured or is disabled, its credentials are not refreshed.", dataSourceName);
            }
        }
    }

    /**
     * Handles a refresh event without specific keys, such as {@code new RefreshEvent()}, by checking every configured datasource.
     */
    private void onFullRefresh() {
        for (String dataSourceName : getConfiguredDataSourceNames()) {
            refreshCredentials(dataSourceName);
        }
    }

    /**
     * Compares the configured credentials of the datasource with the ones last applied to each factory and applies the
     * ones that changed.
     *
     * @param dataSourceName The datasource name
     */
    private void refreshCredentials(String dataSourceName) {
        CredentialsFingerprint initial = knownCredentials.getOrDefault(dataSourceName, NO_CREDENTIALS);
        DataSourceCredentials current = readConfiguredCredentials(dataSourceName);
        CredentialsFingerprint currentFingerprint = fingerprint(current);
        if (isApplied(dataSourceName, initial, currentFingerprint)) {
            return;
        }
        CredentialsRefresh refresh = new CredentialsRefresh(dataSourceName, initial, current, currentFingerprint);
        boolean allApplied = true;
        for (BaseDatasourceFactory datasourceFactory : datasourceFactories.get()) {
            if (!refresh.applyTo(datasourceFactory)) {
                allApplied = false;
            }
        }
        if (allApplied) {
            // every factory has the configured credentials: the next refresh event without a change returns early,
            // without looking up the factories again
            knownCredentials.put(dataSourceName, currentFingerprint);
            appliedCredentials.values().forEach(applied -> applied.remove(dataSourceName));
            appliedCredentials.values().removeIf(Map::isEmpty);
        }
    }

    /**
     * @return whether the credentials are the known ones, and every factory that recorded others has them too
     */
    private boolean isApplied(String dataSourceName, CredentialsFingerprint initial, CredentialsFingerprint current) {
        if (!current.equals(initial)) {
            return false;
        }
        for (Map<String, CredentialsFingerprint> applied : appliedCredentials.values()) {
            if (!current.equals(applied.getOrDefault(dataSourceName, initial))) {
                return false;
            }
        }
        return true;
    }

    /**
     * @return whether the factory updated the credentials, {@code false} if the update failed
     */
    private static boolean notifyCredentialsChanged(BaseDatasourceFactory datasourceFactory, String dataSourceName,
                                                    DataSourceCredentials dataSourceCredentials) {
        if (LOG.isDebugEnabled()) {
            LOG.debug("Datasource [{}] credentials changed [{}]. Trying to refresh connection pool.", dataSourceName,
                dataSourceCredentials.getChangeType());
        }
        try {
            datasourceFactory.dataSourceCredentialsChanged(dataSourceName, dataSourceCredentials);
            return true;
        } catch (Exception e) {
            // do not fail the refresh event publisher or prevent other datasources from being updated,
            // the pool may now use credentials the database rejects until a later refresh event retries the change
            if (LOG.isErrorEnabled()) {
                LOG.error("Failed to update credentials for datasource [{}]. The change is retried by a later refresh event.", dataSourceName, e);
            }
            return false;
        }
    }

    private static void warnIgnoredChange(String dataSourceName, String reason) {
        if (LOG.isWarnEnabled()) {
            LOG.warn("Datasource [{}] {}. Ignoring the credentials change of this datasource.", dataSourceName, reason);
        }
    }

    /**
     * @return the names of the configured datasources, without the disabled ones, which have no pool
     */
    private Collection<String> getConfiguredDataSourceNames() {
        Environment environment = applicationContext.getEnvironment();
        List<String> dataSourceNames = new ArrayList<>(2);
        for (String dataSourceName : environment.getPropertyEntries(BasicJdbcConfiguration.PREFIX)) {
            if (isEnabled(environment, dataSourceName)) {
                dataSourceNames.add(dataSourceName);
            }
        }
        return dataSourceNames;
    }

    /**
     * Same check as {@link JdbcDataSourceEnabled}.
     */
    private static boolean isEnabled(Environment environment, String dataSourceName) {
        String property = BasicJdbcConfiguration.PREFIX + "." + dataSourceName + ".enabled";
        try {
            return environment.getProperty(property, Boolean.class, true);
        } catch (Exception e) {
            // the datasource configuration itself reports an invalid value
            return true;
        }
    }

    private DataSourceCredentials readConfiguredCredentials(String dataSourceName) {
        String prefix = BasicJdbcConfiguration.PREFIX + "." + dataSourceName + ".";
        return new DataSourceCredentials(readProperty(prefix + "username"), readProperty(prefix + "password"));
    }

    private @Nullable String readProperty(String property) {
        try {
            return applicationContext.getProperty(property, String.class).orElse(null);
        } catch (Exception e) {
            // for example an unresolvable placeholder, which the datasource configuration itself will report
            if (LOG.isDebugEnabled()) {
                LOG.debug("Unable to read property [{}]: {}", property, e.getMessage());
            }
            return null;
        }
    }

    private CredentialsFingerprint fingerprint(DataSourceCredentials credentials) {
        return new CredentialsFingerprint(credentials.userName(), digest(credentials.password()));
    }

    private @Nullable String digest(@Nullable String password) {
        if (password == null) {
            return null;
        }
        try {
            MessageDigest messageDigest = MessageDigest.getInstance("SHA-256");
            messageDigest.update(passwordDigestSalt);
            return Base64.getEncoder().encodeToString(messageDigest.digest(password.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            // SHA-256 is required to be supported by every Java platform
            throw new IllegalStateException("SHA-256 is not available", e);
        }
    }

    private static boolean isFullRefresh(Map<String, Object> changes) {
        // same check as the refresh scope does
        return changes == ALL_KEYS;
    }

    /**
     * The last known credentials of a datasource.
     *
     * @param userName The username
     * @param passwordDigest The salted digest of the password
     */
    /**
     * The refresh of the credentials of one datasource, applied to each factory in turn.
     */
    private final class CredentialsRefresh {

        private final String dataSourceName;
        private final CredentialsFingerprint initial;
        private final DataSourceCredentials current;
        private final CredentialsFingerprint currentFingerprint;
        private boolean warned;

        CredentialsRefresh(String dataSourceName, CredentialsFingerprint initial, DataSourceCredentials current,
                           CredentialsFingerprint currentFingerprint) {
            this.dataSourceName = dataSourceName;
            this.initial = initial;
            this.current = current;
            this.currentFingerprint = currentFingerprint;
        }

        /**
         * Applies the credentials that changed since the factory last applied them.
         *
         * @param datasourceFactory The factory
         * @return whether the factory has the configured credentials afterwards
         */
        boolean applyTo(BaseDatasourceFactory datasourceFactory) {
            CredentialsFingerprint previous = appliedCredentials.getOrDefault(datasourceFactory, Map.of()).getOrDefault(dataSourceName, initial);
            boolean userNameChanged = !Objects.equals(previous.userName(), currentFingerprint.userName());
            boolean passwordChanged = !Objects.equals(previous.passwordDigest(), currentFingerprint.passwordDigest());
            if (!userNameChanged && !passwordChanged) {
                return true;
            }
            // never combine a new username with an old password or the other way round, the last applied
            // credentials are kept so the whole change is applied once the configuration is fixed
            String ignored = ignoredChange(userNameChanged, passwordChanged);
            if (ignored != null) {
                if (!warned) {
                    warnIgnoredChange(dataSourceName, ignored);
                    warned = true;
                }
                return false;
            }
            DataSourceCredentials changedCredentials = new DataSourceCredentials(
                userNameChanged ? current.userName() : null,
                passwordChanged ? current.password() : null
            );
            boolean applied = notifyCredentialsChanged(datasourceFactory, dataSourceName, changedCredentials);
            // the factory may have set what it was given before it failed, as DBCP sets the credentials before it
            // restarts the pool: what it was given is applied again with the next refresh event, even a rollback
            CredentialsFingerprint recorded = applied ? currentFingerprint : new CredentialsFingerprint(
                userNameChanged ? UNKNOWN : previous.userName(),
                passwordChanged ? UNKNOWN : previous.passwordDigest()
            );
            appliedCredentials.computeIfAbsent(datasourceFactory, factory -> HashMap.newHashMap(2)).put(dataSourceName, recorded);
            return applied;
        }

        private @Nullable String ignoredChange(boolean userNameChanged, boolean passwordChanged) {
            if (userNameChanged && StringUtils.isEmpty(current.userName())) {
                return "username is changed to empty or could not be read";
            }
            if (passwordChanged && current.password() == null) {
                return "password is removed or could not be read";
            }
            return null;
        }
    }

    private record CredentialsFingerprint(@Nullable String userName, @Nullable String passwordDigest) {
    }
}
