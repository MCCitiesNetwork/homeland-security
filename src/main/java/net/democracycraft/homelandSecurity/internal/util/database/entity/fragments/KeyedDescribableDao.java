package net.democracycraft.homelandSecurity.internal.util.database.entity.fragments;

import net.democracycraft.homelandSecurity.internal.util.database.annotations.Column;
import net.democracycraft.homelandSecurity.internal.util.database.annotations.SqlType;
import net.democracycraft.homelandSecurity.internal.util.database.dao.Dao;

/**
 * DAO fragment mirroring {@code KeyedDescribableDto} in normalized inline form.
 * <p>
 * Not a table; intended to be inherited by concrete table DAOs.
 */
public interface KeyedDescribableDao extends Dao {

    /** Stable lookup key (e.g. "corpse.default"). */
    @Column(name = "key", type = SqlType.VARCHAR, length = 128, nullable = false)
    String getKey();

    /** Namespace for translation keys or categorization (e.g. "homelandsecurity"). */
    @Column(name = "namespace", type = SqlType.VARCHAR, length = 128, nullable = false)
    String getNamespace();

    /** Human-readable name (or translation key name component). */
    @Column(name = "name", type = SqlType.VARCHAR, length = 128, nullable = false)
    String getName();

    /** Longer description text (or translation key). */
    @Column(name = "description", type = SqlType.TEXT, nullable = false)
    String getDescription();
}
