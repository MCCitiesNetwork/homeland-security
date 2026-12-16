-- `jail_inventory` was keyed by the jailing that took the belongings, which let one prisoner hold
-- two rows: a fugitive re-jailed while the belongings from the sentence they escaped were still in
-- the property room. Two rows are two sets of items claiming the same 36 slots, and the release
-- wrote them onto the prisoner one after the other - so the second replaced the first, and a
-- prisoner walked out having lost everything they were arrested with. The key is now the prisoner,
-- so a second set cannot be written in the first place.
--
-- Written to be safe in all three states this can run against:
--   * a brand-new database, where `jail_inventory` does not exist yet - migrations run before the
--     tables are created, so this must not assume the table is there
--   * a database already keyed by the prisoner
--   * production, keyed by the jailing and possibly holding duplicates
--
-- Duplicates are moved aside, never dropped. Each one is somebody's belongings, and a migration
-- that deletes them is the same loss by another route. Whatever loses the key lands in
-- `jail_inventory_orphaned`, oldest confiscation keeping its place, so staff can hand the rest back.

CREATE TABLE IF NOT EXISTS `jail_inventory_orphaned` (
  `jail_change_uuid` VARCHAR(36) NOT NULL,
  `player_unique_identifier` VARCHAR(36) NOT NULL,
  `status` VARCHAR(24) NOT NULL,
  `storage_bytes` MEDIUMBLOB,
  `armor_bytes` MEDIUMBLOB,
  `off_hand_bytes` MEDIUMBLOB,
  `confiscated_at_epoch_ms` BIGINT,
  `released_at_epoch_ms` BIGINT,
  PRIMARY KEY (`jail_change_uuid`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

SET @jail_inventory_exists := (
  SELECT COUNT(*) FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'jail_inventory'
);

SET @already_keyed_by_prisoner := (
  SELECT COUNT(*) FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'jail_inventory'
    AND INDEX_NAME = 'PRIMARY' AND COLUMN_NAME = 'player_unique_identifier'
);

SET @needs_rekey := IF(@jail_inventory_exists > 0 AND @already_keyed_by_prisoner = 0, 1, 0);

-- A row loses the key when another row for the same prisoner was confiscated earlier. The
-- jail_change_uuid breaks a tie so the choice is the same on every run.
SET @statement := IF(
  @needs_rekey > 0,
  'INSERT INTO `jail_inventory_orphaned` SELECT loser.* FROM `jail_inventory` loser WHERE EXISTS (SELECT 1 FROM (SELECT * FROM `jail_inventory`) keeper WHERE keeper.`player_unique_identifier` = loser.`player_unique_identifier` AND (COALESCE(keeper.`confiscated_at_epoch_ms`, 0), keeper.`jail_change_uuid`) < (COALESCE(loser.`confiscated_at_epoch_ms`, 0), loser.`jail_change_uuid`))',
  'DO 0'
);
PREPARE park_duplicate_belongings FROM @statement;
EXECUTE park_duplicate_belongings;
DEALLOCATE PREPARE park_duplicate_belongings;

SET @statement := IF(
  @needs_rekey > 0,
  'DELETE FROM `jail_inventory` WHERE `jail_change_uuid` IN (SELECT `jail_change_uuid` FROM `jail_inventory_orphaned`)',
  'DO 0'
);
PREPARE drop_duplicate_belongings FROM @statement;
EXECUTE drop_duplicate_belongings;
DEALLOCATE PREPARE drop_duplicate_belongings;

-- The old secondary index on the prisoner is what the primary key becomes, so it goes first. Its
-- own guard: a database that never had it must not fail here.
SET @has_prisoner_index := (
  SELECT COUNT(*) FROM information_schema.STATISTICS
  WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'jail_inventory'
    AND INDEX_NAME = 'idx_jail_inventory_player_unique_identifier'
);

SET @statement := IF(
  @needs_rekey > 0 AND @has_prisoner_index > 0,
  'ALTER TABLE `jail_inventory` DROP INDEX `idx_jail_inventory_player_unique_identifier`',
  'DO 0'
);
PREPARE drop_prisoner_index FROM @statement;
EXECUTE drop_prisoner_index;
DEALLOCATE PREPARE drop_prisoner_index;

SET @statement := IF(
  @needs_rekey > 0,
  'ALTER TABLE `jail_inventory` DROP PRIMARY KEY, ADD PRIMARY KEY (`player_unique_identifier`)',
  'DO 0'
);
PREPARE rekey_jail_inventory FROM @statement;
EXECUTE rekey_jail_inventory;
DEALLOCATE PREPARE rekey_jail_inventory;
