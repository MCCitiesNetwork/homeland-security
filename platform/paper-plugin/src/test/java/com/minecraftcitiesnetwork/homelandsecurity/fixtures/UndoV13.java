package com.minecraftcitiesnetwork.homelandsecurity.fixtures;

import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;

/**
 * Puts `Attack` back as a server that has run V1 to V12 has it: the yes or no `lawful` beside
 * `answeringVictimUuid`, filled from `lawfulness` (false for a crime, true for every reason), and
 * `lawfulness` dropped.
 * <p>
 * Not what an operator runs. That is {@code docs/database/V10-rollback.sql}.
 */
public final class UndoV13 {

    /** The statements, in order. */
    public static final List<String> STATEMENTS = List.of(
            "ALTER TABLE `Attack` ADD COLUMN `lawful` BOOLEAN NULL AFTER `answeringVictimUuid`",
            "UPDATE `Attack` SET `lawful` = IF(`lawfulness` IS NULL, NULL, `lawfulness` <> 'CRIME')",
            "ALTER TABLE `Attack` DROP COLUMN `lawfulness`");

    private UndoV13() {
    }

    /** Runs them. */
    public static void run(Statement statement) throws SQLException {
        for (String sql : STATEMENTS) {
            statement.execute(sql);
        }
    }
}
