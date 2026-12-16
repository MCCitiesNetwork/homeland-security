-- Five columns the code treats as required become NOT NULL: `Investigation`.`investigationType`, and
-- `InvestigationScannerLocation`.`xCoordinate`, `yCoordinate`, `zCoordinate` and `worldUniqueIdentifier`.
-- The plugin never wrote a NULL to any of them. Production held none when this was written.
--
-- A row that does hold a NULL stops the step. Nothing is deleted, defaulted or guessed: each column is
-- counted first, and one with NULLs raises an error that names it. The check is ours because MariaDB
-- refuses the ALTER by itself only in strict mode, and a session that is not strict would change a NULL
-- to 0 or to an empty string without a word. All five are counted before any is changed, so a refused
-- step leaves every column as it was. The step is not recorded, so the next boot tries it again. The
-- query that finds the rows, and what to do with them, are in docs/database/V11.md. The way back is in
-- docs/database/V10-rollback.sql, which makes the five columns NULL again before it renames anything.
--
-- MESSAGE_TEXT holds 128 characters and the longest refusal here is 111 with a one-digit count, so a
-- count would have to reach about seventeen digits to be cut. A longer message would lose its end.
--
-- A column keeps its type. Each MODIFY of a text column names utf8mb4 and utf8mb4_unicode_ci, the
-- character set and collation the shipped tables give it, so the step does not depend on a table's
-- default and a column already set that way is not converted. MODIFY replaces the whole column
-- definition, and one that left them out would take the table's default.
--
-- Written to be safe in all three states this can run against:
--   * a brand-new database, where the tables do not exist yet - migrations run before the tables
--     are created, and table creation makes the columns NOT NULL itself
--   * a table with a column that can still be NULL, which is production
--   * a table where they are already NOT NULL, because the same jar boots twice

-- Investigation.investigationType: stop if any row holds a NULL.

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'Investigation' AND COLUMN_NAME = 'investigationType' AND IS_NULLABLE = 'YES') > 0;

SET @nulls := 0;

SET @statement := IF(
  @run,
  'SELECT COUNT(*) INTO @nulls FROM `Investigation` WHERE `investigationType` IS NULL',
  'DO 0'
);

PREPARE count_nulls_0 FROM @statement;
EXECUTE count_nulls_0;
DEALLOCATE PREPARE count_nulls_0;

SET @statement := IF(
  @nulls > 0,
  CONCAT('SIGNAL SQLSTATE ''45000'' SET MESSAGE_TEXT = ''V11 refused: Investigation.investigationType holds NULL in ', @nulls, ' rows. See docs/database/V11.md.'''),
  'DO 0'
);

PREPARE refuse_0 FROM @statement;
EXECUTE refuse_0;
DEALLOCATE PREPARE refuse_0;

-- InvestigationScannerLocation.xCoordinate: stop if any row holds a NULL.

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'InvestigationScannerLocation' AND COLUMN_NAME = 'xCoordinate' AND IS_NULLABLE = 'YES') > 0;

SET @nulls := 0;

SET @statement := IF(
  @run,
  'SELECT COUNT(*) INTO @nulls FROM `InvestigationScannerLocation` WHERE `xCoordinate` IS NULL',
  'DO 0'
);

PREPARE count_nulls_1 FROM @statement;
EXECUTE count_nulls_1;
DEALLOCATE PREPARE count_nulls_1;

SET @statement := IF(
  @nulls > 0,
  CONCAT('SIGNAL SQLSTATE ''45000'' SET MESSAGE_TEXT = ''V11 refused: InvestigationScannerLocation.xCoordinate holds NULL in ', @nulls, ' rows. See docs/database/V11.md.'''),
  'DO 0'
);

PREPARE refuse_1 FROM @statement;
EXECUTE refuse_1;
DEALLOCATE PREPARE refuse_1;

-- InvestigationScannerLocation.yCoordinate: stop if any row holds a NULL.

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'InvestigationScannerLocation' AND COLUMN_NAME = 'yCoordinate' AND IS_NULLABLE = 'YES') > 0;

SET @nulls := 0;

SET @statement := IF(
  @run,
  'SELECT COUNT(*) INTO @nulls FROM `InvestigationScannerLocation` WHERE `yCoordinate` IS NULL',
  'DO 0'
);

PREPARE count_nulls_2 FROM @statement;
EXECUTE count_nulls_2;
DEALLOCATE PREPARE count_nulls_2;

SET @statement := IF(
  @nulls > 0,
  CONCAT('SIGNAL SQLSTATE ''45000'' SET MESSAGE_TEXT = ''V11 refused: InvestigationScannerLocation.yCoordinate holds NULL in ', @nulls, ' rows. See docs/database/V11.md.'''),
  'DO 0'
);

PREPARE refuse_2 FROM @statement;
EXECUTE refuse_2;
DEALLOCATE PREPARE refuse_2;

-- InvestigationScannerLocation.zCoordinate: stop if any row holds a NULL.

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'InvestigationScannerLocation' AND COLUMN_NAME = 'zCoordinate' AND IS_NULLABLE = 'YES') > 0;

SET @nulls := 0;

SET @statement := IF(
  @run,
  'SELECT COUNT(*) INTO @nulls FROM `InvestigationScannerLocation` WHERE `zCoordinate` IS NULL',
  'DO 0'
);

PREPARE count_nulls_3 FROM @statement;
EXECUTE count_nulls_3;
DEALLOCATE PREPARE count_nulls_3;

SET @statement := IF(
  @nulls > 0,
  CONCAT('SIGNAL SQLSTATE ''45000'' SET MESSAGE_TEXT = ''V11 refused: InvestigationScannerLocation.zCoordinate holds NULL in ', @nulls, ' rows. See docs/database/V11.md.'''),
  'DO 0'
);

PREPARE refuse_3 FROM @statement;
EXECUTE refuse_3;
DEALLOCATE PREPARE refuse_3;

-- InvestigationScannerLocation.worldUniqueIdentifier: stop if any row holds a NULL.

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'InvestigationScannerLocation' AND COLUMN_NAME = 'worldUniqueIdentifier' AND IS_NULLABLE = 'YES') > 0;

SET @nulls := 0;

SET @statement := IF(
  @run,
  'SELECT COUNT(*) INTO @nulls FROM `InvestigationScannerLocation` WHERE `worldUniqueIdentifier` IS NULL',
  'DO 0'
);

PREPARE count_nulls_4 FROM @statement;
EXECUTE count_nulls_4;
DEALLOCATE PREPARE count_nulls_4;

SET @statement := IF(
  @nulls > 0,
  CONCAT('SIGNAL SQLSTATE ''45000'' SET MESSAGE_TEXT = ''V11 refused: InvestigationScannerLocation.worldUniqueIdentifier holds NULL in ', @nulls, ' rows. See docs/database/V11.md.'''),
  'DO 0'
);

PREPARE refuse_4 FROM @statement;
EXECUTE refuse_4;
DEALLOCATE PREPARE refuse_4;

-- Investigation: make the columns NOT NULL.

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'Investigation' AND IS_NULLABLE = 'YES' AND (COLUMN_NAME = 'investigationType'));

SET @statement := IF(
  @run > 0,
  'ALTER TABLE `Investigation`
    MODIFY `investigationType` VARCHAR(36) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL',
  'DO 0'
);

PREPARE make_required_0 FROM @statement;
EXECUTE make_required_0;
DEALLOCATE PREPARE make_required_0;

-- InvestigationScannerLocation: make the columns NOT NULL.

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'InvestigationScannerLocation' AND IS_NULLABLE = 'YES' AND (COLUMN_NAME = 'xCoordinate' OR COLUMN_NAME = 'yCoordinate' OR COLUMN_NAME = 'zCoordinate' OR COLUMN_NAME = 'worldUniqueIdentifier'));

SET @statement := IF(
  @run > 0,
  'ALTER TABLE `InvestigationScannerLocation`
    MODIFY `xCoordinate` INT NOT NULL,
    MODIFY `yCoordinate` INT NOT NULL,
    MODIFY `zCoordinate` INT NOT NULL,
    MODIFY `worldUniqueIdentifier` VARCHAR(36) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NOT NULL',
  'DO 0'
);

PREPARE make_required_1 FROM @statement;
EXECUTE make_required_1;
DEALLOCATE PREPARE make_required_1;
