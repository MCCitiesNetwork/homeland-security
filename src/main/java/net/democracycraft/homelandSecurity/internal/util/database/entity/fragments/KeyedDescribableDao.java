package net.democracycraft.homelandSecurity.internal.util.database.entity.fragments;

import net.democracycraft.democracyLib.api.database.annotations.Column;
import net.democracycraft.democracyLib.api.database.annotations.SqlType;

/**
 * DAO fragment mirroring {@code KeyedDescribableDto} in normalized inline form.
 * <p>
 * Not a table; intended to be inherited by concrete table DAOs.
 */
public interface KeyedDescribableDao {

    /** Stable lookup key (e.g. "corpse.default"). */
    @Column(name = "key_name", nullable = false, type = SqlType.VARCHAR, length = 128)
    String getKey();

    /** Namespace for translation keys or categorization (e.g. "homelandsecurity"). */
    @Column(name = "namespace", nullable = false, type = SqlType.VARCHAR, length = 64)
    String getNamespace();

    /** Human-readable name (or translation key name component). */
    @Column(name = "name", nullable = false, type = SqlType.VARCHAR, length = 128)
    String getName();

    /** Longer description text (or translation key). */
    @Column(name = "description", nullable = false, type = SqlType.TEXT)
    String getDescription();
}
