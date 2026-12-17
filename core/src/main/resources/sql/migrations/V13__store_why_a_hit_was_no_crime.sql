-- `Attack.lawful`, whether a hit was no crime as it landed, becomes `Attack.lawfulness`, why it was:
--   CRIME    a crime as it landed
--   DUEL     between two duellists, or in the grace after their duel was interrupted
--   CONSENT  the victim had consented to being killed
--   PLACE    the victim was in a world or region that opens no case
--   UNKNOWN  lawful, stored before the reason was kept
-- NULL, as before, on a hit stored before V9, which said nothing of it.
--
-- The reason decides whether a hit opens an exchange: a duel's does not, consent's and the place's do.
-- The rows already there kept only yes or no, so a lawful one becomes UNKNOWN, which the plugin reads
-- per pair of players in a fight: a duel when both sides landed one, consent when only one did.
--
-- Written to be safe in all three states this can run against, each step on its own:
--   * a brand-new database, where the table does not exist yet - migrations run before the tables
--     are created, and table creation adds the column itself
--   * an existing table with `lawful` and without `lawfulness`, which is production
--   * a table that already has `lawfulness` and no `lawful`, because the same jar boots twice

SET @needs_lawfulness := (
  SELECT COUNT(*) = 0
  FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'Attack'
    AND COLUMN_NAME = 'lawfulness'
) AND (
  SELECT COUNT(*) > 0
  FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'Attack'
);

SET @statement := IF(
  @needs_lawfulness,
  'ALTER TABLE `Attack` ADD COLUMN `lawfulness` VARCHAR(16) NULL AFTER `answeringVictimUuid`',
  'DO 0'
);

PREPARE add_lawfulness FROM @statement;
EXECUTE add_lawfulness;
DEALLOCATE PREPARE add_lawfulness;

SET @has_lawful := (
  SELECT COUNT(*) > 0
  FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'Attack'
    AND COLUMN_NAME = 'lawful'
);

SET @statement := IF(
  @has_lawful,
  'UPDATE `Attack` SET `lawfulness` = IF(`lawful`, ''UNKNOWN'', ''CRIME'') WHERE `lawful` IS NOT NULL',
  'DO 0'
);

PREPARE fill_lawfulness FROM @statement;
EXECUTE fill_lawfulness;
DEALLOCATE PREPARE fill_lawfulness;

SET @statement := IF(
  @has_lawful,
  'ALTER TABLE `Attack` DROP COLUMN `lawful`',
  'DO 0'
);

PREPARE drop_lawful FROM @statement;
EXECUTE drop_lawful;
DEALLOCATE PREPARE drop_lawful;
