package com.jvn.core.diagnostics.runtime_logs.warnings.warning_factories;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;

/**
 * Keeps one instance for each key. Warning factories use it so that the same problem always gets the same
 * factory, which can then warn only once.
 *
 * <p>Instances are never removed. The cache is thread-safe.
 *
 * @param <T> type of the instances
 */
public final class WarningInstanceCache<T> {

    private final Map<String, T> instances = new ConcurrentHashMap<>();

    /**
     * Returns the instance stored for a key, creating it first if there is none.
     *
     * @param key identifies the instance; not {@code null}
     * @param factory creates the instance; it must not use this cache itself
     * @return the instance, or {@code null} if the factory returned {@code null}
     */
    public T getOrCreate(String key, Supplier<T> factory) {
        return instances.computeIfAbsent(key, k -> factory.get());
    }
}