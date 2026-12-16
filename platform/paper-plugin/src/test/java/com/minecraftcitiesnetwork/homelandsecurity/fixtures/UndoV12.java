package com.minecraftcitiesnetwork.homelandsecurity.fixtures;

import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

/**
 * Puts the tables back as a server that has run V1 to V11 has them, for a test that starts from
 * there: the later tellings of a bystander told twice of the same attack are deleted, keeping the
 * earliest of each, since the narrower key allows one; then the five columns are dropped and the
 * notices' key narrowed again.
 * <p>
 * Not what an operator runs. That is {@code docs/database/V10-rollback.sql}, which goes back past
 * V10 as well, and which {@code SchemaLifeOfAHitIT} and {@code SchemaRenameIT} run themselves.
 */
public final class UndoV12 {

    /** The statements, in order. */
    public static final List<String> STATEMENTS = List.of(
            "DELETE later FROM `StepInNotice` later JOIN `StepInNotice` earlier"
                    + " ON earlier.`investigationUuid` = later.`investigationUuid` AND earlier.`attackerUuid` = later.`attackerUuid`"
                    + " AND earlier.`victimUuid` = later.`victimUuid` AND earlier.`bystanderUuid` = later.`bystanderUuid`"
                    + " AND earlier.`toldAtEpochMs` < later.`toldAtEpochMs`",
            "ALTER TABLE `Attack` DROP COLUMN `attackerLife`, DROP COLUMN `victimSideLife`",
            "ALTER TABLE `StepInNotice` DROP COLUMN `attackerLife`, DROP COLUMN `victimLife`, DROP COLUMN `bystanderLife`,"
                    + " DROP PRIMARY KEY, ADD PRIMARY KEY (`investigationUuid`, `attackerUuid`, `victimUuid`, `bystanderUuid`)");

    private UndoV12() {
    }

    /** Runs them. */
    public static void run(Statement statement) throws SQLException {
        for (String sql : STATEMENTS) {
            statement.execute(sql);
        }
    }
}
