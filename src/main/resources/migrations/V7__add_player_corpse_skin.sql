-- A player corpse now keeps the skin its player died in: two new nullable columns on
-- `player_corpse_clues`, the texture value and its signature.
--
-- Null is the right value for every row already there. Those corpses were saved without a skin, and
-- loading one still looks the skin up as it always did.
--
-- Written to be safe in all three states this can run against:
--   * a brand-new database, where the table does not exist yet - migrations run before the tables
--     are created, and table creation adds the columns itself
--   * an existing table without the columns, which is production
--   * a table that already has them, because the same jar boots twice
SET @needs_skin := (
  SELECT COUNT(*) = 0
  FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'player_corpse_clues'
    AND COLUMN_NAME = 'skin_value'
) AND (
  SELECT COUNT(*) > 0
  FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'player_corpse_clues'
);

SET @statement := IF(
  @needs_skin,
  'ALTER TABLE `player_corpse_clues` ADD COLUMN `skin_value` TEXT NULL, ADD COLUMN `skin_signature` TEXT NULL',
  'DO 0'
);

PREPARE add_skin FROM @statement;
EXECUTE add_skin;
DEALLOCATE PREPARE add_skin;
