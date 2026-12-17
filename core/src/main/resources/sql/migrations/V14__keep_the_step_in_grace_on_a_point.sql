-- A wanted point keeps the rule it was judged by, so `/hs admin audit` can judge it again by that rule.
-- The rule has a fourth number now, the step-in grace: how long after the deceased killed the person
-- somebody was told they may defend that their first blow on the deceased still counted as stepping in.
-- `judgedStepInGraceMs` holds it, on `WantedLevelHistory` and on `RecordVoidCharge`, which copies a point
-- a void took off a record.
--
-- NULL on every point stored before this, whose grace was never kept: the audit judges it by the grace as it stands.
--
-- Written to be safe in all three states this can run against, each step on its own:
--   * a brand-new database, where the tables do not exist yet - migrations run before the tables
--     are created, and table creation adds the column itself
--   * existing tables without the column, which is production
--   * tables that already have the column, because the same jar boots twice

SET @statement := IF(
  (SELECT COUNT(*) = 0 FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'WantedLevelHistory' AND COLUMN_NAME = 'judgedStepInGraceMs')
  AND (SELECT COUNT(*) > 0 FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'WantedLevelHistory'),
  'ALTER TABLE `WantedLevelHistory` ADD COLUMN `judgedStepInGraceMs` BIGINT NULL AFTER `judgedDefendOthers`',
  'DO 0'
);

PREPARE add_history_grace FROM @statement;
EXECUTE add_history_grace;
DEALLOCATE PREPARE add_history_grace;

SET @statement := IF(
  (SELECT COUNT(*) = 0 FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'RecordVoidCharge' AND COLUMN_NAME = 'judgedStepInGraceMs')
  AND (SELECT COUNT(*) > 0 FROM information_schema.TABLES
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'RecordVoidCharge'),
  'ALTER TABLE `RecordVoidCharge` ADD COLUMN `judgedStepInGraceMs` BIGINT NULL AFTER `judgedDefendOthers`',
  'DO 0'
);

PREPARE add_void_charge_grace FROM @statement;
EXECUTE add_void_charge_grace;
DEALLOCATE PREPARE add_void_charge_grace;
