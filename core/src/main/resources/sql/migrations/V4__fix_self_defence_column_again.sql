-- V2 was written to rename `is_selfe_defense` to `is_self_defence` and named the wrong table, so it
-- matched nothing. Its statements ran without error, which is all the migrator asks: version 2 was
-- recorded and committed, and the typo lived on.
--
-- V2 has since been corrected in place, and that is enough for a database which had not yet reached
-- version 2. It does nothing for one that had. The migrator skips any step at or below the recorded
-- version, so on every database that ran the broken V2 the corrected file will never be read again.
-- The only way to reach those is a new version, which is this.
--
-- Same logic as the corrected V2, and idempotent for the same reasons: a no-op on a database that
-- has already been put right, whether by the corrected V2 or by hand.
--
-- Handles every state of the real table: it does not exist yet, only the typo is present (rename),
-- only the correct name is present (nothing to do), or both are present (drop the leftover typo,
-- since the correct column already holds the value).
SET @has_typo := (
  SELECT COUNT(*)
  FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'murder-investigations'
    AND COLUMN_NAME = 'is_selfe_defense'
);

SET @has_correct := (
  SELECT COUNT(*)
  FROM information_schema.COLUMNS
  WHERE TABLE_SCHEMA = DATABASE()
    AND TABLE_NAME = 'murder-investigations'
    AND COLUMN_NAME = 'is_self_defence'
);

-- Both present means a hand-run ADD COLUMN put the correct name alongside the typo, so the typo
-- still holds the real values and the new column holds whatever it defaulted to. Carry them across
-- before dropping. SelfDefenceResolver recomputes this column on load and would repair it anyway,
-- but a migration should leave the data right on its own terms rather than on another component's.
SET @statement := IF(
  @has_typo > 0 AND @has_correct > 0,
  'UPDATE `murder-investigations` SET `is_self_defence` = `is_selfe_defense`',
  'DO 0'
);
PREPARE carry_self_defence_across FROM @statement;
EXECUTE carry_self_defence_across;
DEALLOCATE PREPARE carry_self_defence_across;

SET @statement := IF(
  @has_typo = 0,
  'DO 0',
  IF(
    @has_correct > 0,
    'ALTER TABLE `murder-investigations` DROP COLUMN `is_selfe_defense`',
    'ALTER TABLE `murder-investigations` CHANGE COLUMN `is_selfe_defense` `is_self_defence` BOOLEAN NOT NULL'
  )
);

PREPARE fix_self_defence_again FROM @statement;
EXECUTE fix_self_defence_again;
DEALLOCATE PREPARE fix_self_defence_again;
