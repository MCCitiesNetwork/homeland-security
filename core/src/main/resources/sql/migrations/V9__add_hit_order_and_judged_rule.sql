-- New nullable columns on three tables.
--
-- `attacks`.`dealt_order` is where a hit came in its fight. A hit's time is stored to the second,
-- and most fights have several hits in one second, so after a restart their order was not known and
-- who struck first could read either way. Null on every row already there: their order was never
-- stored, and they go on being read in the order the database returns them.
--
-- `attacks` gains what a hit could only say as it landed: who answers for it, who it was on, and
-- whether it was lawful. `answering_attacker_uuid` is the player behind the attacker - a pet's owner,
-- whoever lit the explosion - and null when nobody is. `answering_victim_uuid` is the victim, or the
-- owner of the pet it landed on. `lawful` is whether it was no crime there and then: a duel between
-- the two, a victim who had consented, a place that makes no case. By the time a case is judged the
-- pet may be dead and the duel over, so none of it can be worked out again. All three are null on
-- every row already there, which is read as the attacker answering for itself and the hit unlawful.
--
-- `wanted_level_history` gains the rule a point for a solved case was judged by - the window, the
-- share, and whether defending somebody else counted - so that a point can be judged again later by
-- the rule that was in force when it was filed. Null on every row already there, and on every point
-- that no rule judged, such as one an officer filed by hand.
--
-- `wanted_level_history`.`victim_unique_identifier` is the victim an officer named on a point filed
-- by hand. It was kept as a name inside `metadata`; the plugin fills this column from those names
-- once, after it has started, because a name cannot be turned into an account here.
--
-- `record_void_charges` gains the same four columns, so that a point a void took off comes back
-- from a reinstate with its victim and the rule it was judged by.
--
-- Written to be safe in all three states this can run against:
--   * a brand-new database, where the tables do not exist yet - migrations run before the tables
--     are created, and table creation adds the columns itself
--   * an existing table without a column, which is production
--   * a table that already has it, because the same jar boots twice

SET @needs_order := (
  SELECT COUNT(*) = 0
  FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'attacks'
    AND COLUMN_NAME = 'dealt_order'
) AND (
  SELECT COUNT(*) > 0
  FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'attacks'
);

SET @statement := IF(
  @needs_order,
  'ALTER TABLE `attacks` ADD COLUMN `dealt_order` INT NULL',
  'DO 0'
);

PREPARE add_order FROM @statement;
EXECUTE add_order;
DEALLOCATE PREPARE add_order;

SET @needs_window := (
  SELECT COUNT(*) = 0
  FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'wanted_level_history'
    AND COLUMN_NAME = 'judged_window_ms'
) AND (
  SELECT COUNT(*) > 0
  FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'wanted_level_history'
);

SET @statement := IF(
  @needs_window,
  'ALTER TABLE `wanted_level_history` ADD COLUMN `judged_window_ms` BIGINT NULL',
  'DO 0'
);

PREPARE add_window FROM @statement;
EXECUTE add_window;
DEALLOCATE PREPARE add_window;

SET @needs_share := (
  SELECT COUNT(*) = 0
  FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'wanted_level_history'
    AND COLUMN_NAME = 'judged_share'
) AND (
  SELECT COUNT(*) > 0
  FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'wanted_level_history'
);

SET @statement := IF(
  @needs_share,
  'ALTER TABLE `wanted_level_history` ADD COLUMN `judged_share` DOUBLE NULL',
  'DO 0'
);

PREPARE add_share FROM @statement;
EXECUTE add_share;
DEALLOCATE PREPARE add_share;

SET @needs_defend_others := (
  SELECT COUNT(*) = 0
  FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'wanted_level_history'
    AND COLUMN_NAME = 'judged_defend_others'
) AND (
  SELECT COUNT(*) > 0
  FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'wanted_level_history'
);

SET @statement := IF(
  @needs_defend_others,
  'ALTER TABLE `wanted_level_history` ADD COLUMN `judged_defend_others` BOOLEAN NULL',
  'DO 0'
);

PREPARE add_defend_others FROM @statement;
EXECUTE add_defend_others;
DEALLOCATE PREPARE add_defend_others;

SET @needs_victim := (
  SELECT COUNT(*) = 0
  FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'wanted_level_history'
    AND COLUMN_NAME = 'victim_unique_identifier'
) AND (
  SELECT COUNT(*) > 0
  FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'wanted_level_history'
);

SET @statement := IF(
  @needs_victim,
  'ALTER TABLE `wanted_level_history` ADD COLUMN `victim_unique_identifier` VARCHAR(36) NULL',
  'DO 0'
);

PREPARE add_victim FROM @statement;
EXECUTE add_victim;
DEALLOCATE PREPARE add_victim;

SET @needs_void_window := (
  SELECT COUNT(*) = 0
  FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'record_void_charges'
    AND COLUMN_NAME = 'judged_window_ms'
) AND (
  SELECT COUNT(*) > 0
  FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'record_void_charges'
);

SET @statement := IF(
  @needs_void_window,
  'ALTER TABLE `record_void_charges` ADD COLUMN `judged_window_ms` BIGINT NULL',
  'DO 0'
);

PREPARE add_void_window FROM @statement;
EXECUTE add_void_window;
DEALLOCATE PREPARE add_void_window;

SET @needs_void_share := (
  SELECT COUNT(*) = 0
  FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'record_void_charges'
    AND COLUMN_NAME = 'judged_share'
) AND (
  SELECT COUNT(*) > 0
  FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'record_void_charges'
);

SET @statement := IF(
  @needs_void_share,
  'ALTER TABLE `record_void_charges` ADD COLUMN `judged_share` DOUBLE NULL',
  'DO 0'
);

PREPARE add_void_share FROM @statement;
EXECUTE add_void_share;
DEALLOCATE PREPARE add_void_share;

SET @needs_void_defend_others := (
  SELECT COUNT(*) = 0
  FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'record_void_charges'
    AND COLUMN_NAME = 'judged_defend_others'
) AND (
  SELECT COUNT(*) > 0
  FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'record_void_charges'
);

SET @statement := IF(
  @needs_void_defend_others,
  'ALTER TABLE `record_void_charges` ADD COLUMN `judged_defend_others` BOOLEAN NULL',
  'DO 0'
);

PREPARE add_void_defend_others FROM @statement;
EXECUTE add_void_defend_others;
DEALLOCATE PREPARE add_void_defend_others;

SET @needs_void_victim := (
  SELECT COUNT(*) = 0
  FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'record_void_charges'
    AND COLUMN_NAME = 'victim_unique_identifier'
) AND (
  SELECT COUNT(*) > 0
  FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'record_void_charges'
);

SET @statement := IF(
  @needs_void_victim,
  'ALTER TABLE `record_void_charges` ADD COLUMN `victim_unique_identifier` VARCHAR(36) NULL',
  'DO 0'
);

PREPARE add_void_victim FROM @statement;
EXECUTE add_void_victim;
DEALLOCATE PREPARE add_void_victim;

SET @needs_answering_attacker := (
  SELECT COUNT(*) = 0
  FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'attacks'
    AND COLUMN_NAME = 'answering_attacker_uuid'
) AND (
  SELECT COUNT(*) > 0
  FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'attacks'
);

SET @statement := IF(
  @needs_answering_attacker,
  'ALTER TABLE `attacks` ADD COLUMN `answering_attacker_uuid` VARCHAR(36) NULL',
  'DO 0'
);

PREPARE add_answering_attacker FROM @statement;
EXECUTE add_answering_attacker;
DEALLOCATE PREPARE add_answering_attacker;

SET @needs_answering_victim := (
  SELECT COUNT(*) = 0
  FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'attacks'
    AND COLUMN_NAME = 'answering_victim_uuid'
) AND (
  SELECT COUNT(*) > 0
  FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'attacks'
);

SET @statement := IF(
  @needs_answering_victim,
  'ALTER TABLE `attacks` ADD COLUMN `answering_victim_uuid` VARCHAR(36) NULL',
  'DO 0'
);

PREPARE add_answering_victim FROM @statement;
EXECUTE add_answering_victim;
DEALLOCATE PREPARE add_answering_victim;

SET @needs_lawful := (
  SELECT COUNT(*) = 0
  FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'attacks'
    AND COLUMN_NAME = 'lawful'
) AND (
  SELECT COUNT(*) > 0
  FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'attacks'
);

SET @statement := IF(
  @needs_lawful,
  'ALTER TABLE `attacks` ADD COLUMN `lawful` BOOLEAN NULL',
  'DO 0'
);

PREPARE add_lawful FROM @statement;
EXECUTE add_lawful;
DEALLOCATE PREPARE add_lawful;
