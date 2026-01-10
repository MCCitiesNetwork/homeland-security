package net.democracycraft.homelandSecurity.internal.util.database.annotations;

import net.democracycraft.homelandSecurity.internal.util.database.dao.Dao;

import java.lang.annotation.*;

/**
 * Declares the physical table name for a DAO-backed table.
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface Table {

    /** @return the table name in MySQL. */
    String value();

    /**
     * Concrete implementation for this DAO.
     * <p>
     * The implementation is used by the infrastructure to materialize SELECT results.
     */
    Class<? extends Dao> implementation();
}
