package com.minecraftcitiesnetwork.homelandsecurity.fixtures;

import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

/**
 * Puts the wanted points back as a server that has run V1 to V13 has them: no `judgedStepInGraceMs`
 * on `WantedLevelHistory` or `RecordVoidCharge`.
 * <p>
 * Not what an operator runs. That is {@code docs/database/V10-rollback.sql}.
 */
public final class UndoV14 {

    /** The statements, in order. */
    public static final List<String> STATEMENTS = List.of(
            "ALTER TABLE `WantedLevelHistory` DROP COLUMN `judgedStepInGraceMs`",
            "ALTER TABLE `RecordVoidCharge` DROP COLUMN `judgedStepInGraceMs`");

    private UndoV14() {
    }

    /** Runs them. */
    public static void run(Statement statement) throws SQLException {
        for (String sql : STATEMENTS) {
            statement.execute(sql);
        }
    }
}
