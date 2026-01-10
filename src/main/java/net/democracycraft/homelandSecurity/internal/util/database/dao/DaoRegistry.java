package net.democracycraft.homelandSecurity.internal.util.database.dao;

import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Simple runtime registry to allow application-level cascades between DAOs.
 */
public final class DaoRegistry {

    private static final Map<Class<?>, Object> DAOS = new ConcurrentHashMap<>();

    private DaoRegistry() {
    }

    public static <T> void register(Class<T> daoType, T daoInstance) {
        DAOS.put(Objects.requireNonNull(daoType, "daoType"), Objects.requireNonNull(daoInstance, "daoInstance"));
    }

    @SuppressWarnings("unchecked")
    public static <T> T get(Class<T> daoType) {
        return (T) DAOS.get(daoType);
    }
}

