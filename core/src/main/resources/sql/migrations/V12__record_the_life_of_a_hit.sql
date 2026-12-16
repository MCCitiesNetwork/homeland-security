-- Two new nullable columns on `Attack`, which say which life of each side a hit is of. A life is
-- numbered by how many times that player had died since the server started: 0 until their first
-- death, 1 after it, and so on. A number is only ever compared with another of the same player in the
-- same fight, which never outlives a restart.
--
-- `attackerLife`: the life of whoever answers for a hit that its harm was begun in. A burn they lit, an
-- arrow they loosed, or their pet biting while they are dead, is of the life that ended.
--
-- `victimSideLife`: the life of whoever's side a hit is on that it lands on. A hit on somebody's pet
-- while they are dead lands on the life that ended.
--
-- Three new nullable columns on `StepInNotice`: `attackerLife`, `victimLife` and `bystanderLife`,
-- the life of each of the three a notice was told in. It tells that bystander, in that life, that they
-- may defend that life of the victim from that life of the attacker. A bystander who dies and comes
-- back is told again, so `StepInNotice` can hold two notices for the same three players: its primary
-- key takes `toldAtEpochMs` as well.
--
-- NULL on every row already there: none of it was ever kept, and such a hit or notice is judged as it
-- always was. Nothing is backfilled.
--
-- Written to be safe in all three states this can run against, for each column and the key on its own:
--   * a brand-new database, where the table does not exist yet - migrations run before the tables
--     are created, and table creation adds the columns itself
--   * an existing table without the column, which is production
--   * a table that already has it, because the same jar boots twice

SET @needs_attacker_life := (
  SELECT COUNT(*) = 0
  FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'Attack'
    AND COLUMN_NAME = 'attackerLife'
) AND (
  SELECT COUNT(*) > 0
  FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'Attack'
);

SET @statement := IF(
  @needs_attacker_life,
  'ALTER TABLE `Attack` ADD COLUMN `attackerLife` INT NULL',
  'DO 0'
);

PREPARE add_attacker_life FROM @statement;
EXECUTE add_attacker_life;
DEALLOCATE PREPARE add_attacker_life;

SET @needs_victim_side := (
  SELECT COUNT(*) = 0
  FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'Attack'
    AND COLUMN_NAME = 'victimSideLife'
) AND (
  SELECT COUNT(*) > 0
  FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'Attack'
);

SET @statement := IF(
  @needs_victim_side,
  'ALTER TABLE `Attack` ADD COLUMN `victimSideLife` INT NULL',
  'DO 0'
);

PREPARE add_victim_side FROM @statement;
EXECUTE add_victim_side;
DEALLOCATE PREPARE add_victim_side;

SET @needs_notice_attacker_life := (
  SELECT COUNT(*) = 0
  FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'StepInNotice'
    AND COLUMN_NAME = 'attackerLife'
) AND (
  SELECT COUNT(*) > 0
  FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'StepInNotice'
);

SET @statement := IF(
  @needs_notice_attacker_life,
  'ALTER TABLE `StepInNotice` ADD COLUMN `attackerLife` INT NULL',
  'DO 0'
);

PREPARE add_needs_notice_attacker_life FROM @statement;
EXECUTE add_needs_notice_attacker_life;
DEALLOCATE PREPARE add_needs_notice_attacker_life;

SET @needs_notice_victim_life := (
  SELECT COUNT(*) = 0
  FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'StepInNotice'
    AND COLUMN_NAME = 'victimLife'
) AND (
  SELECT COUNT(*) > 0
  FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'StepInNotice'
);

SET @statement := IF(
  @needs_notice_victim_life,
  'ALTER TABLE `StepInNotice` ADD COLUMN `victimLife` INT NULL',
  'DO 0'
);

PREPARE add_needs_notice_victim_life FROM @statement;
EXECUTE add_needs_notice_victim_life;
DEALLOCATE PREPARE add_needs_notice_victim_life;

SET @needs_notice_bystander_life := (
  SELECT COUNT(*) = 0
  FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'StepInNotice'
    AND COLUMN_NAME = 'bystanderLife'
) AND (
  SELECT COUNT(*) > 0
  FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'StepInNotice'
);

SET @statement := IF(
  @needs_notice_bystander_life,
  'ALTER TABLE `StepInNotice` ADD COLUMN `bystanderLife` INT NULL',
  'DO 0'
);

PREPARE add_needs_notice_bystander_life FROM @statement;
EXECUTE add_needs_notice_bystander_life;
DEALLOCATE PREPARE add_needs_notice_bystander_life;

SET @needs_notice_key := (
  SELECT COUNT(*) = 0
  FROM information_schema.KEY_COLUMN_USAGE
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'StepInNotice'
    AND CONSTRAINT_NAME = 'PRIMARY'
    AND COLUMN_NAME = 'toldAtEpochMs'
) AND (
  SELECT COUNT(*) > 0
  FROM information_schema.TABLES
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'StepInNotice'
);

SET @statement := IF(
  @needs_notice_key,
  'ALTER TABLE `StepInNotice` DROP PRIMARY KEY, ADD PRIMARY KEY (`investigationUuid`, `attackerUuid`, `victimUuid`, `bystanderUuid`, `toldAtEpochMs`)',
  'DO 0'
);

PREPARE widen_notice_key FROM @statement;
EXECUTE widen_notice_key;
DEALLOCATE PREPARE widen_notice_key;
