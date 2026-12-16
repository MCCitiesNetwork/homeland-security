-- A wanted charge now carries the minutes of sentence it adds, and a removal names the one charge
-- it takes back. Both are new nullable columns on `wanted_level_history`.
--
-- Null is the right value for every row already there. A charge with no minutes of its own is
-- priced at minutes-per-wanted-point, which is exactly how every existing charge was priced, and no
-- existing row removed a named charge.
--
-- Written to be safe in all three states this can run against:
--   * a brand-new database, where the table does not exist yet - migrations run before the tables
--     are created, and table creation adds both columns itself
--   * an existing table without the columns, which is production
--   * a table that already has them, because the same jar boots twice
SET @needs_sentence_minutes := (
  SELECT COUNT(*) = 0
  FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'wanted_level_history'
    AND COLUMN_NAME = 'sentence_minutes'
) AND (
  SELECT COUNT(*) > 0
  FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'wanted_level_history'
);

SET @statement := IF(
  @needs_sentence_minutes,
  'ALTER TABLE `wanted_level_history` ADD COLUMN `sentence_minutes` INT NULL',
  'DO 0'
);

PREPARE add_sentence_minutes FROM @statement;
EXECUTE add_sentence_minutes;
DEALLOCATE PREPARE add_sentence_minutes;

SET @needs_removes_change_uuid := (
  SELECT COUNT(*) = 0
  FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'wanted_level_history'
    AND COLUMN_NAME = 'removes_change_uuid'
) AND (
  SELECT COUNT(*) > 0
  FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'wanted_level_history'
);

SET @statement := IF(
  @needs_removes_change_uuid,
  'ALTER TABLE `wanted_level_history` ADD COLUMN `removes_change_uuid` VARCHAR(36) NULL',
  'DO 0'
);

PREPARE add_removes_change_uuid FROM @statement;
EXECUTE add_removes_change_uuid;
DEALLOCATE PREPARE add_removes_change_uuid;
