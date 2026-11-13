-- A void can now be marked upheld by a reviewer: two new nullable columns on `record_voids`, when it
-- was upheld and who upheld it.
--
-- Null is the right value for every row already there. Nobody has reviewed those voids yet, so each
-- one is left to review.
--
-- Written to be safe in all three states this can run against:
--   * a brand-new database, where the table does not exist yet - migrations run before the tables
--     are created, and table creation adds the columns itself
--   * an existing table without the columns, which is production
--   * a table that already has them, because the same jar boots twice
SET @needs_review := (
  SELECT COUNT(*) = 0
  FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'record_voids'
    AND COLUMN_NAME = 'reviewed_at_epoch_ms'
) AND (
  SELECT COUNT(*) > 0
  FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'record_voids'
);

SET @statement := IF(
  @needs_review,
  'ALTER TABLE `record_voids` ADD COLUMN `reviewed_at_epoch_ms` BIGINT NULL, ADD COLUMN `reviewed_by_unique_identifier` VARCHAR(36) NULL',
  'DO 0'
);

PREPARE add_review FROM @statement;
EXECUTE add_review;
DEALLOCATE PREPARE add_review;
