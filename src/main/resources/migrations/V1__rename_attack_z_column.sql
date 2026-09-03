-- The z coordinate of an attack was declared as `attack_<_location` - a typo for `z` that reached
-- production and became the real column name, because CREATE TABLE IF NOT EXISTS never revisits a
-- table that already exists. Harmless in practice, since every generated query quotes identifiers,
-- but wrong for anyone reading the table by hand.
--
-- Written to be safe in all three states this can run against:
--   * a brand-new database, where `attacks` does not exist yet - migrations run before the tables
--     are created, so this must not assume the table is there
--   * a database already carrying the new name
--   * production, carrying the old one
SET @needs_rename := (
  SELECT COUNT(*)
  FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'attacks'
    AND COLUMN_NAME = 'attack_<_location'
);

SET @statement := IF(
  @needs_rename > 0,
  'ALTER TABLE `attacks` CHANGE COLUMN `attack_<_location` `attack_z_location` DOUBLE NOT NULL',
  'DO 0'
);

PREPARE rename_attack_z FROM @statement;
EXECUTE rename_attack_z;
DEALLOCATE PREPARE rename_attack_z;
