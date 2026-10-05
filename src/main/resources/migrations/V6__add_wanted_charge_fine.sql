-- A wanted charge now carries the fine it costs, in cents, levied when the player is jailed for it.
-- It is a new nullable column on `wanted_level_history`.
--
-- Null is the right value for every row already there. A charge with no fine of its own costs
-- nothing, and charges filed before fines existed must never be billed after the fact.
--
-- Written to be safe in all three states this can run against:
--   * a brand-new database, where the table does not exist yet - migrations run before the tables
--     are created, and table creation adds the column itself
--   * an existing table without the column, which is production
--   * a table that already has it, because the same jar boots twice
SET @needs_fine_cents := (
  SELECT COUNT(*) = 0
  FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'wanted_level_history'
    AND COLUMN_NAME = 'fine_cents'
) AND (
  SELECT COUNT(*) > 0
  FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'wanted_level_history'
);

SET @statement := IF(
  @needs_fine_cents,
  'ALTER TABLE `wanted_level_history` ADD COLUMN `fine_cents` BIGINT NULL',
  'DO 0'
);

PREPARE add_fine_cents FROM @statement;
EXECUTE add_fine_cents;
DEALLOCATE PREPARE add_fine_cents;
