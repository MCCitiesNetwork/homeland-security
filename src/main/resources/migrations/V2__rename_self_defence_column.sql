-- `is_selfe_defense` was a typo for `is_self_defence`, twice over: a stray "e" in the middle, and
-- the American spelling where every other name in this codebase uses the British one. Like the
-- attack z column, it reached production and became the real name, because CREATE TABLE IF NOT
-- EXISTS never revisits a table that already exists.
--
-- The table itself is `murder-investigations` with a HYPHEN - the name @Table("murder-investigations")
-- produces - not the underscore convention the rest of the schema uses. An earlier version of this
-- migration targeted the underscore name, so it silently matched nothing and the typo lived on;
-- a hand-run ADD COLUMN then left some databases carrying BOTH names at once.
--
-- Handles every state on the real table: it does not exist yet, only the typo is present (rename),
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

SET @statement := IF(
  @has_typo = 0,
  'DO 0',
  IF(
    @has_correct > 0,
    'ALTER TABLE `murder-investigations` DROP COLUMN `is_selfe_defense`',
    'ALTER TABLE `murder-investigations` CHANGE COLUMN `is_selfe_defense` `is_self_defence` BOOLEAN NOT NULL'
  )
);

PREPARE fix_self_defence FROM @statement;
EXECUTE fix_self_defence;
DEALLOCATE PREPARE fix_self_defence;
