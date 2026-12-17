-- Undoes V14__keep_the_step_in_grace_on_a_point.sql, V13__store_why_a_hit_was_no_crime.sql, V12__record_the_life_of_a_hit.sql,
-- V11__require_five_columns.sql, then V10__rename_tables_and_columns.sql: a hit's reason back to a
-- yes or no, the step-in grace dropped from the wanted points, the life columns dropped, the five columns V11 made NOT NULL allowed to be NULL again,
-- every table and column back to its snake_case name, and the version table back to `schema_version`
-- with every step from the tenth on forgotten.
--
-- Run it by hand, with the server stopped, only to go back to a jar from before V10. That jar
-- cannot read the new names, and a jar with V10 would rename everything again at its next boot.
-- Past V13, V12 and V11, nothing but names changes, and no row is read or written, apart from the
-- version rows and `Attack.lawful`, which is filled back from `lawfulness`.
--
-- Safe to run twice, and against a database V10 only half finished: each step runs only where the
-- new name, or what V12 or V13 added, is still there.

-- First, V14__keep_the_step_in_grace_on_a_point.sql is undone: `judgedStepInGraceMs` dropped from
-- `WantedLevelHistory` and `RecordVoidCharge`. Each step runs only where the column is still there.

SET @statement := IF(
  (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'WantedLevelHistory' AND COLUMN_NAME = 'judgedStepInGraceMs') > 0,
  'ALTER TABLE `WantedLevelHistory` DROP COLUMN `judgedStepInGraceMs`',
  'DO 0'
);

PREPARE drop_history_grace FROM @statement;
EXECUTE drop_history_grace;
DEALLOCATE PREPARE drop_history_grace;

SET @statement := IF(
  (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'RecordVoidCharge' AND COLUMN_NAME = 'judgedStepInGraceMs') > 0,
  'ALTER TABLE `RecordVoidCharge` DROP COLUMN `judgedStepInGraceMs`',
  'DO 0'
);

PREPARE drop_void_charge_grace FROM @statement;
EXECUTE drop_void_charge_grace;
DEALLOCATE PREPARE drop_void_charge_grace;

-- Then V13__store_why_a_hit_was_no_crime.sql is undone: `lawful` back beside `answeringVictimUuid`,
-- false for a crime and true for every reason, NULL where nothing was said, and `lawfulness` dropped.
-- Each step runs only where `lawfulness` is still there.

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'Attack' AND COLUMN_NAME = 'lawfulness') > 0;

SET @statement := IF(
  @run AND (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'Attack' AND COLUMN_NAME = 'lawful') = 0,
  'ALTER TABLE `Attack` ADD COLUMN `lawful` BOOLEAN NULL AFTER `answeringVictimUuid`',
  'DO 0'
);

PREPARE add_lawful FROM @statement;
EXECUTE add_lawful;
DEALLOCATE PREPARE add_lawful;

SET @statement := IF(
  @run,
  'UPDATE `Attack` SET `lawful` = IF(`lawfulness` IS NULL, NULL, `lawfulness` <> ''CRIME'')',
  'DO 0'
);

PREPARE fill_lawful FROM @statement;
EXECUTE fill_lawful;
DEALLOCATE PREPARE fill_lawful;

SET @statement := IF(
  @run,
  'ALTER TABLE `Attack` DROP COLUMN `lawfulness`',
  'DO 0'
);

PREPARE drop_lawfulness FROM @statement;
EXECUTE drop_lawfulness;
DEALLOCATE PREPARE drop_lawfulness;

-- Then V12__record_the_life_of_a_hit.sql is undone: the five life columns dropped, and the key of
-- `StepInNotice` narrowed back. Each step runs only where what V12 added is still there.
--
-- A bystander told twice of the same attack has two notices, which the narrower key cannot hold: the
-- later tellings are deleted first, keeping the earliest of each.

SET @run := (SELECT COUNT(*) FROM information_schema.KEY_COLUMN_USAGE WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'StepInNotice' AND CONSTRAINT_NAME = 'PRIMARY' AND COLUMN_NAME = 'toldAtEpochMs') > 0;

SET @statement := IF(
  @run,
  'DELETE later FROM `StepInNotice` later JOIN `StepInNotice` earlier
    ON earlier.`investigationUuid` = later.`investigationUuid` AND earlier.`attackerUuid` = later.`attackerUuid`
    AND earlier.`victimUuid` = later.`victimUuid` AND earlier.`bystanderUuid` = later.`bystanderUuid`
    AND earlier.`toldAtEpochMs` < later.`toldAtEpochMs`',
  'DO 0'
);

PREPARE forget_later_tellings FROM @statement;
EXECUTE forget_later_tellings;
DEALLOCATE PREPARE forget_later_tellings;

SET @statement := IF(
  @run,
  'ALTER TABLE `StepInNotice` DROP PRIMARY KEY, ADD PRIMARY KEY (`investigationUuid`, `attackerUuid`, `victimUuid`, `bystanderUuid`)',
  'DO 0'
);

PREPARE narrow_notice_key FROM @statement;
EXECUTE narrow_notice_key;
DEALLOCATE PREPARE narrow_notice_key;

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'Attack' AND COLUMN_NAME = 'attackerLife') > 0;

SET @statement := IF(
  @run,
  'ALTER TABLE `Attack` DROP COLUMN `attackerLife`',
  'DO 0'
);

PREPARE drop_life_0 FROM @statement;
EXECUTE drop_life_0;
DEALLOCATE PREPARE drop_life_0;

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'Attack' AND COLUMN_NAME = 'victimSideLife') > 0;

SET @statement := IF(
  @run,
  'ALTER TABLE `Attack` DROP COLUMN `victimSideLife`',
  'DO 0'
);

PREPARE drop_life_1 FROM @statement;
EXECUTE drop_life_1;
DEALLOCATE PREPARE drop_life_1;

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'StepInNotice' AND COLUMN_NAME = 'attackerLife') > 0;

SET @statement := IF(
  @run,
  'ALTER TABLE `StepInNotice` DROP COLUMN `attackerLife`',
  'DO 0'
);

PREPARE drop_life_2 FROM @statement;
EXECUTE drop_life_2;
DEALLOCATE PREPARE drop_life_2;

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'StepInNotice' AND COLUMN_NAME = 'victimLife') > 0;

SET @statement := IF(
  @run,
  'ALTER TABLE `StepInNotice` DROP COLUMN `victimLife`',
  'DO 0'
);

PREPARE drop_life_3 FROM @statement;
EXECUTE drop_life_3;
DEALLOCATE PREPARE drop_life_3;

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'StepInNotice' AND COLUMN_NAME = 'bystanderLife') > 0;

SET @statement := IF(
  @run,
  'ALTER TABLE `StepInNotice` DROP COLUMN `bystanderLife`',
  'DO 0'
);

PREPARE drop_life_4 FROM @statement;
EXECUTE drop_life_4;
DEALLOCATE PREPARE drop_life_4;

-- Then V11, while the columns still have their new names: each of the five may be NULL again.
-- A MODIFY replaces the whole column definition, so each text column names its character set and
-- collation, as V11 did, and does not take the table's default.

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'Investigation' AND COLUMN_NAME = 'investigationType' AND IS_NULLABLE = 'NO') > 0;

SET @statement := IF(
  @run,
  'ALTER TABLE `Investigation` MODIFY `investigationType` VARCHAR(36) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL',
  'DO 0'
);

PREPARE allow_null_0 FROM @statement;
EXECUTE allow_null_0;
DEALLOCATE PREPARE allow_null_0;

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'InvestigationScannerLocation' AND COLUMN_NAME = 'xCoordinate' AND IS_NULLABLE = 'NO') > 0;

SET @statement := IF(
  @run,
  'ALTER TABLE `InvestigationScannerLocation` MODIFY `xCoordinate` INT NULL',
  'DO 0'
);

PREPARE allow_null_1 FROM @statement;
EXECUTE allow_null_1;
DEALLOCATE PREPARE allow_null_1;

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'InvestigationScannerLocation' AND COLUMN_NAME = 'yCoordinate' AND IS_NULLABLE = 'NO') > 0;

SET @statement := IF(
  @run,
  'ALTER TABLE `InvestigationScannerLocation` MODIFY `yCoordinate` INT NULL',
  'DO 0'
);

PREPARE allow_null_2 FROM @statement;
EXECUTE allow_null_2;
DEALLOCATE PREPARE allow_null_2;

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'InvestigationScannerLocation' AND COLUMN_NAME = 'zCoordinate' AND IS_NULLABLE = 'NO') > 0;

SET @statement := IF(
  @run,
  'ALTER TABLE `InvestigationScannerLocation` MODIFY `zCoordinate` INT NULL',
  'DO 0'
);

PREPARE allow_null_3 FROM @statement;
EXECUTE allow_null_3;
DEALLOCATE PREPARE allow_null_3;

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'InvestigationScannerLocation' AND COLUMN_NAME = 'worldUniqueIdentifier' AND IS_NULLABLE = 'NO') > 0;

SET @statement := IF(
  @run,
  'ALTER TABLE `InvestigationScannerLocation` MODIFY `worldUniqueIdentifier` VARCHAR(36) CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci NULL',
  'DO 0'
);

PREPARE allow_null_4 FROM @statement;
EXECUTE allow_null_4;
DEALLOCATE PREPARE allow_null_4;

-- Then V10 itself: every table and column back to its old name.

-- `Investigation` becomes `investigations`.

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'Investigation' AND COLUMN_NAME = 'titlePlainText') > 0;

SET @statement := IF(
  @run,
  'ALTER TABLE `Investigation`
    RENAME COLUMN `titlePlainText` TO `title_plain_text`,
    RENAME COLUMN `createdAtEpochMs` TO `created_at_epoch_ms`,
    RENAME COLUMN `investigationType` TO `investigation_type`,
    RENAME COLUMN `investigationUniqueIdentifier` TO `investigation_unique_identifier`',
  'DO 0'
);

PREPARE rename_columns_0 FROM @statement;
EXECUTE rename_columns_0;
DEALLOCATE PREPARE rename_columns_0;

SET @run := (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'Investigation') > 0
  AND NOT (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'investigations') > 0;

SET @statement := IF(
  @run,
  'RENAME TABLE `Investigation` TO `investigations`',
  'DO 0'
);

PREPARE rename_table_0 FROM @statement;
EXECUTE rename_table_0;
DEALLOCATE PREPARE rename_table_0;

-- `RecordVoid` becomes `record_voids`.

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'RecordVoid' AND COLUMN_NAME = 'voidUuid') > 0;

SET @statement := IF(
  @run,
  'ALTER TABLE `RecordVoid`
    RENAME COLUMN `voidUuid` TO `void_uuid`,
    RENAME COLUMN `voidKind` TO `void_kind`,
    RENAME COLUMN `investigationUniqueIdentifier` TO `investigation_unique_identifier`,
    RENAME COLUMN `voidedAtEpochMs` TO `voided_at_epoch_ms`,
    RENAME COLUMN `voidedByUniqueIdentifier` TO `voided_by_unique_identifier`,
    RENAME COLUMN `recordsErased` TO `records_erased`,
    RENAME COLUMN `jailingsErased` TO `jailings_erased`,
    RENAME COLUMN `playersReleased` TO `players_released`,
    RENAME COLUMN `fineCentsCancelled` TO `fine_cents_cancelled`,
    RENAME COLUMN `reviewedAtEpochMs` TO `reviewed_at_epoch_ms`,
    RENAME COLUMN `reviewedByUniqueIdentifier` TO `reviewed_by_unique_identifier`',
  'DO 0'
);

PREPARE rename_columns_1 FROM @statement;
EXECUTE rename_columns_1;
DEALLOCATE PREPARE rename_columns_1;

SET @run := (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'RecordVoid') > 0
  AND NOT (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'record_voids') > 0;

SET @statement := IF(
  @run,
  'RENAME TABLE `RecordVoid` TO `record_voids`',
  'DO 0'
);

PREPARE rename_table_1 FROM @statement;
EXECUTE rename_table_1;
DEALLOCATE PREPARE rename_table_1;

-- `RecordVoidCharge` becomes `record_void_charges`.

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'RecordVoidCharge' AND COLUMN_NAME = 'changeUuid') > 0;

SET @statement := IF(
  @run,
  'ALTER TABLE `RecordVoidCharge`
    RENAME COLUMN `changeUuid` TO `change_uuid`,
    RENAME COLUMN `voidUuid` TO `void_uuid`,
    RENAME COLUMN `criminalUniqueIdentifier` TO `criminal_unique_identifier`,
    RENAME COLUMN `investigationUniqueIdentifier` TO `investigation_unique_identifier`,
    RENAME COLUMN `changedAtEpochMs` TO `changed_at_epoch_ms`,
    RENAME COLUMN `wantedPoints` TO `wanted_points`,
    RENAME COLUMN `sentenceMinutes` TO `sentence_minutes`,
    RENAME COLUMN `fineCents` TO `fine_cents`,
    RENAME COLUMN `judgedWindowMs` TO `judged_window_ms`,
    RENAME COLUMN `judgedShare` TO `judged_share`,
    RENAME COLUMN `judgedDefendOthers` TO `judged_defend_others`,
    RENAME COLUMN `victimUniqueIdentifier` TO `victim_unique_identifier`',
  'DO 0'
);

PREPARE rename_columns_2 FROM @statement;
EXECUTE rename_columns_2;
DEALLOCATE PREPARE rename_columns_2;

SET @run := (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'RecordVoidCharge') > 0
  AND NOT (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'record_void_charges') > 0;

SET @statement := IF(
  @run,
  'RENAME TABLE `RecordVoidCharge` TO `record_void_charges`',
  'DO 0'
);

PREPARE rename_table_2 FROM @statement;
EXECUTE rename_table_2;
DEALLOCATE PREPARE rename_table_2;

-- `InvestigationScannerLocation` becomes `investigation_scanner_locations`.

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'InvestigationScannerLocation' AND COLUMN_NAME = 'uniqueIdentifier') > 0;

SET @statement := IF(
  @run,
  'ALTER TABLE `InvestigationScannerLocation`
    RENAME COLUMN `uniqueIdentifier` TO `unique_identifier`,
    RENAME COLUMN `xCoordinate` TO `x_coordinate`,
    RENAME COLUMN `yCoordinate` TO `y_coordinate`,
    RENAME COLUMN `zCoordinate` TO `z_coordinate`,
    RENAME COLUMN `worldUniqueIdentifier` TO `world_unique_identifier`',
  'DO 0'
);

PREPARE rename_columns_3 FROM @statement;
EXECUTE rename_columns_3;
DEALLOCATE PREPARE rename_columns_3;

SET @run := (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'InvestigationScannerLocation') > 0
  AND NOT (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'investigation_scanner_locations') > 0;

SET @statement := IF(
  @run,
  'RENAME TABLE `InvestigationScannerLocation` TO `investigation_scanner_locations`',
  'DO 0'
);

PREPARE rename_table_3 FROM @statement;
EXECUTE rename_table_3;
DEALLOCATE PREPARE rename_table_3;

-- `InvestigationProgressSession` becomes `investigation_progress_sessions`.

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'InvestigationProgressSession' AND COLUMN_NAME = 'sessionId') > 0;

SET @statement := IF(
  @run,
  'ALTER TABLE `InvestigationProgressSession`
    RENAME COLUMN `sessionId` TO `session_id`,
    RENAME COLUMN `investigationId` TO `investigation_id`,
    RENAME COLUMN `detectiveId` TO `detective_id`,
    RENAME COLUMN `cluesFound` TO `clues_found`,
    RENAME COLUMN `startedAtEpochMs` TO `started_at_epoch_ms`,
    RENAME COLUMN `updatedAtEpochMs` TO `updated_at_epoch_ms`,
    RENAME COLUMN `endedAtEpochMs` TO `ended_at_epoch_ms`',
  'DO 0'
);

PREPARE rename_columns_4 FROM @statement;
EXECUTE rename_columns_4;
DEALLOCATE PREPARE rename_columns_4;

SET @run := (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'InvestigationProgressSession') > 0
  AND NOT (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'investigation_progress_sessions') > 0;

SET @statement := IF(
  @run,
  'RENAME TABLE `InvestigationProgressSession` TO `investigation_progress_sessions`',
  'DO 0'
);

PREPARE rename_table_4 FROM @statement;
EXECUTE rename_table_4;
DEALLOCATE PREPARE rename_table_4;

-- `InvestigationSessionClue` becomes `investigation_session_clues`.

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'InvestigationSessionClue' AND COLUMN_NAME = 'entryId') > 0;

SET @statement := IF(
  @run,
  'ALTER TABLE `InvestigationSessionClue`
    RENAME COLUMN `entryId` TO `entry_id`,
    RENAME COLUMN `sessionId` TO `session_id`,
    RENAME COLUMN `clueId` TO `clue_id`,
    RENAME COLUMN `discoveryType` TO `discovery_type`,
    RENAME COLUMN `discoveredAtEpochMs` TO `discovered_at_epoch_ms`',
  'DO 0'
);

PREPARE rename_columns_5 FROM @statement;
EXECUTE rename_columns_5;
DEALLOCATE PREPARE rename_columns_5;

SET @run := (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'InvestigationSessionClue') > 0
  AND NOT (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'investigation_session_clues') > 0;

SET @statement := IF(
  @run,
  'RENAME TABLE `InvestigationSessionClue` TO `investigation_session_clues`',
  'DO 0'
);

PREPARE rename_table_5 FROM @statement;
EXECUTE rename_table_5;
DEALLOCATE PREPARE rename_table_5;

-- `InvestigationSessionAward` becomes `investigation_session_awards`.

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'InvestigationSessionAward' AND COLUMN_NAME = 'awardId') > 0;

SET @statement := IF(
  @run,
  'ALTER TABLE `InvestigationSessionAward`
    RENAME COLUMN `awardId` TO `award_id`,
    RENAME COLUMN `sessionId` TO `session_id`,
    RENAME COLUMN `awardedAtEpochMs` TO `awarded_at_epoch_ms`',
  'DO 0'
);

PREPARE rename_columns_6 FROM @statement;
EXECUTE rename_columns_6;
DEALLOCATE PREPARE rename_columns_6;

SET @run := (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'InvestigationSessionAward') > 0
  AND NOT (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'investigation_session_awards') > 0;

SET @statement := IF(
  @run,
  'RENAME TABLE `InvestigationSessionAward` TO `investigation_session_awards`',
  'DO 0'
);

PREPARE rename_table_6 FROM @statement;
EXECUTE rename_table_6;
DEALLOCATE PREPARE rename_table_6;

-- `Fight` becomes `fights`.

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'Fight' AND COLUMN_NAME = 'investigationUuid') > 0;

SET @statement := IF(
  @run,
  'ALTER TABLE `Fight`
    RENAME COLUMN `investigationUuid` TO `investigation_uuid`,
    RENAME COLUMN `fightUniqueIdentifier` TO `fight_unique_identifier`,
    RENAME COLUMN `fightStartEpochMs` TO `fight_start_epoch_ms`,
    RENAME COLUMN `fightEndEpochMs` TO `fight_end_epoch_ms`',
  'DO 0'
);

PREPARE rename_columns_7 FROM @statement;
EXECUTE rename_columns_7;
DEALLOCATE PREPARE rename_columns_7;

SET @run := (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'Fight') > 0
  AND NOT (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'fights') > 0;

SET @statement := IF(
  @run,
  'RENAME TABLE `Fight` TO `fights`',
  'DO 0'
);

PREPARE rename_table_7 FROM @statement;
EXECUTE rename_table_7;
DEALLOCATE PREPARE rename_table_7;

-- `Attack` becomes `attacks`.

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'Attack' AND COLUMN_NAME = 'uniqueIdentifier') > 0;

SET @statement := IF(
  @run,
  'ALTER TABLE `Attack`
    RENAME COLUMN `uniqueIdentifier` TO `unique_identifier`,
    RENAME COLUMN `investigationUuid` TO `investigation_uuid`,
    RENAME COLUMN `damageType` TO `damage_type`,
    RENAME COLUMN `timestampEpochMs` TO `timestamp_epoch_ms`,
    RENAME COLUMN `victimUuid` TO `victim_uuid`,
    RENAME COLUMN `attackXLocation` TO `attack_x_location`,
    RENAME COLUMN `attackYLocation` TO `attack_y_location`,
    RENAME COLUMN `attackZLocation` TO `attack_z_location`,
    RENAME COLUMN `wasHit` TO `was_hit`,
    RENAME COLUMN `wasLethal` TO `was_lethal`,
    RENAME COLUMN `attackerUuid` TO `attacker_uuid`,
    RENAME COLUMN `damagerEntityType` TO `damager_entity_type`,
    RENAME COLUMN `weaponBytes` TO `weapon_bytes`,
    RENAME COLUMN `projectileBytes` TO `projectile_bytes`,
    RENAME COLUMN `dealtOrder` TO `dealt_order`,
    RENAME COLUMN `answeringAttackerUuid` TO `answering_attacker_uuid`,
    RENAME COLUMN `answeringVictimUuid` TO `answering_victim_uuid`',
  'DO 0'
);

PREPARE rename_columns_8 FROM @statement;
EXECUTE rename_columns_8;
DEALLOCATE PREPARE rename_columns_8;

SET @run := (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'Attack') > 0
  AND NOT (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'attacks') > 0;

SET @statement := IF(
  @run,
  'RENAME TABLE `Attack` TO `attacks`',
  'DO 0'
);

PREPARE rename_table_8 FROM @statement;
EXECUTE rename_table_8;
DEALLOCATE PREPARE rename_table_8;

-- `StepInNotice` becomes `step_in_notices`.

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'StepInNotice' AND COLUMN_NAME = 'investigationUuid') > 0;

SET @statement := IF(
  @run,
  'ALTER TABLE `StepInNotice`
    RENAME COLUMN `investigationUuid` TO `investigation_uuid`,
    RENAME COLUMN `attackerUuid` TO `attacker_uuid`,
    RENAME COLUMN `victimUuid` TO `victim_uuid`,
    RENAME COLUMN `bystanderUuid` TO `bystander_uuid`,
    RENAME COLUMN `toldAtEpochMs` TO `told_at_epoch_ms`',
  'DO 0'
);

PREPARE rename_columns_9 FROM @statement;
EXECUTE rename_columns_9;
DEALLOCATE PREPARE rename_columns_9;

SET @run := (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'StepInNotice') > 0
  AND NOT (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'step_in_notices') > 0;

SET @statement := IF(
  @run,
  'RENAME TABLE `StepInNotice` TO `step_in_notices`',
  'DO 0'
);

PREPARE rename_table_9 FROM @statement;
EXECUTE rename_table_9;
DEALLOCATE PREPARE rename_table_9;

-- `MurderInvestigation` becomes `murder-investigations`.

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'MurderInvestigation' AND COLUMN_NAME = 'investigationUniqueIdentifier') > 0;

SET @statement := IF(
  @run,
  'ALTER TABLE `MurderInvestigation`
    RENAME COLUMN `investigationUniqueIdentifier` TO `investigation_unique_identifier`,
    RENAME COLUMN `isSelfDefence` TO `is_self_defence`,
    RENAME COLUMN `corpseClueInvestigationUuid` TO `corpse_clue_investigation_uuid`,
    RENAME COLUMN `deathCause` TO `death_cause`',
  'DO 0'
);

PREPARE rename_columns_10 FROM @statement;
EXECUTE rename_columns_10;
DEALLOCATE PREPARE rename_columns_10;

SET @run := (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'MurderInvestigation') > 0
  AND NOT (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'murder-investigations') > 0;

SET @statement := IF(
  @run,
  'RENAME TABLE `MurderInvestigation` TO `murder-investigations`',
  'DO 0'
);

PREPARE rename_table_10 FROM @statement;
EXECUTE rename_table_10;
DEALLOCATE PREPARE rename_table_10;

-- `PlayerCorpseClue` becomes `player_corpse_clues`.

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'PlayerCorpseClue' AND COLUMN_NAME = 'keyName') > 0;

SET @statement := IF(
  @run,
  'ALTER TABLE `PlayerCorpseClue`
    RENAME COLUMN `keyName` TO `key_name`,
    RENAME COLUMN `investigationUuid` TO `investigation_uuid`,
    RENAME COLUMN `clueUniqueIdentifier` TO `clue_unique_identifier`,
    RENAME COLUMN `clueType` TO `clue_type`,
    RENAME COLUMN `worldUniqueIdentifier` TO `world_unique_identifier`,
    RENAME COLUMN `clueXLocation` TO `clue_x_location`,
    RENAME COLUMN `clueYLocation` TO `clue_y_location`,
    RENAME COLUMN `clueZLocation` TO `clue_z_location`,
    RENAME COLUMN `clueYaw` TO `clue_yaw`,
    RENAME COLUMN `cluePitch` TO `clue_pitch`,
    RENAME COLUMN `ownerEntityUniqueIdentifier` TO `owner_entity_unique_identifier`,
    RENAME COLUMN `timeOfDeathEpochMs` TO `time_of_death_epoch_ms`,
    RENAME COLUMN `skinValue` TO `skin_value`,
    RENAME COLUMN `skinSignature` TO `skin_signature`',
  'DO 0'
);

PREPARE rename_columns_11 FROM @statement;
EXECUTE rename_columns_11;
DEALLOCATE PREPARE rename_columns_11;

SET @run := (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'PlayerCorpseClue') > 0
  AND NOT (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'player_corpse_clues') > 0;

SET @statement := IF(
  @run,
  'RENAME TABLE `PlayerCorpseClue` TO `player_corpse_clues`',
  'DO 0'
);

PREPARE rename_table_11 FROM @statement;
EXECUTE rename_table_11;
DEALLOCATE PREPARE rename_table_11;

-- `TameableCorpseClue` becomes `tameable_corpse_clues`.

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'TameableCorpseClue' AND COLUMN_NAME = 'keyName') > 0;

SET @statement := IF(
  @run,
  'ALTER TABLE `TameableCorpseClue`
    RENAME COLUMN `keyName` TO `key_name`,
    RENAME COLUMN `investigationUuid` TO `investigation_uuid`,
    RENAME COLUMN `clueUniqueIdentifier` TO `clue_unique_identifier`,
    RENAME COLUMN `clueType` TO `clue_type`,
    RENAME COLUMN `worldUniqueIdentifier` TO `world_unique_identifier`,
    RENAME COLUMN `clueXLocation` TO `clue_x_location`,
    RENAME COLUMN `clueYLocation` TO `clue_y_location`,
    RENAME COLUMN `clueZLocation` TO `clue_z_location`,
    RENAME COLUMN `clueYaw` TO `clue_yaw`,
    RENAME COLUMN `cluePitch` TO `clue_pitch`,
    RENAME COLUMN `ownerEntityUniqueIdentifier` TO `owner_entity_unique_identifier`,
    RENAME COLUMN `timeOfDeathEpochMs` TO `time_of_death_epoch_ms`,
    RENAME COLUMN `entityUuid` TO `entity_uuid`,
    RENAME COLUMN `entityType` TO `entity_type`,
    RENAME COLUMN `tameableOwnerUuid` TO `tameable_owner_uuid`,
    RENAME COLUMN `petSerializedComponentName` TO `pet_serialized_component_name`,
    RENAME COLUMN `collarColor` TO `collar_color`',
  'DO 0'
);

PREPARE rename_columns_12 FROM @statement;
EXECUTE rename_columns_12;
DEALLOCATE PREPARE rename_columns_12;

SET @run := (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'TameableCorpseClue') > 0
  AND NOT (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'tameable_corpse_clues') > 0;

SET @statement := IF(
  @run,
  'RENAME TABLE `TameableCorpseClue` TO `tameable_corpse_clues`',
  'DO 0'
);

PREPARE rename_table_12 FROM @statement;
EXECUTE rename_table_12;
DEALLOCATE PREPARE rename_table_12;

-- `ItemClue` becomes `item_clues`.

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'ItemClue' AND COLUMN_NAME = 'keyName') > 0;

SET @statement := IF(
  @run,
  'ALTER TABLE `ItemClue`
    RENAME COLUMN `keyName` TO `key_name`,
    RENAME COLUMN `investigationUuid` TO `investigation_uuid`,
    RENAME COLUMN `clueUniqueIdentifier` TO `clue_unique_identifier`,
    RENAME COLUMN `clueType` TO `clue_type`,
    RENAME COLUMN `worldUniqueIdentifier` TO `world_unique_identifier`,
    RENAME COLUMN `clueXLocation` TO `clue_x_location`,
    RENAME COLUMN `clueYLocation` TO `clue_y_location`,
    RENAME COLUMN `clueZLocation` TO `clue_z_location`,
    RENAME COLUMN `clueYaw` TO `clue_yaw`,
    RENAME COLUMN `cluePitch` TO `clue_pitch`,
    RENAME COLUMN `ownerUuid` TO `owner_uuid`,
    RENAME COLUMN `itemBytes` TO `item_bytes`',
  'DO 0'
);

PREPARE rename_columns_13 FROM @statement;
EXECUTE rename_columns_13;
DEALLOCATE PREPARE rename_columns_13;

SET @run := (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'ItemClue') > 0
  AND NOT (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'item_clues') > 0;

SET @statement := IF(
  @run,
  'RENAME TABLE `ItemClue` TO `item_clues`',
  'DO 0'
);

PREPARE rename_table_13 FROM @statement;
EXECUTE rename_table_13;
DEALLOCATE PREPARE rename_table_13;

-- `InvestigationDetective` becomes `investigation_detectives`.

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'InvestigationDetective' AND COLUMN_NAME = 'assignmentUniqueIdentifier') > 0;

SET @statement := IF(
  @run,
  'ALTER TABLE `InvestigationDetective`
    RENAME COLUMN `assignmentUniqueIdentifier` TO `assignment_unique_identifier`,
    RENAME COLUMN `investigationUniqueIdentifier` TO `investigation_unique_identifier`,
    RENAME COLUMN `detectiveUniqueIdentifier` TO `detective_unique_identifier`',
  'DO 0'
);

PREPARE rename_columns_14 FROM @statement;
EXECUTE rename_columns_14;
DEALLOCATE PREPARE rename_columns_14;

SET @run := (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'InvestigationDetective') > 0
  AND NOT (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'investigation_detectives') > 0;

SET @statement := IF(
  @run,
  'RENAME TABLE `InvestigationDetective` TO `investigation_detectives`',
  'DO 0'
);

PREPARE rename_table_14 FROM @statement;
EXECUTE rename_table_14;
DEALLOCATE PREPARE rename_table_14;

-- `PoliceRecord` becomes `police_records`.

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'PoliceRecord' AND COLUMN_NAME = 'playerUniqueIdentifier') > 0;

SET @statement := IF(
  @run,
  'ALTER TABLE `PoliceRecord`
    RENAME COLUMN `playerUniqueIdentifier` TO `player_unique_identifier`,
    RENAME COLUMN `createdAtEpochMs` TO `created_at_epoch_ms`',
  'DO 0'
);

PREPARE rename_columns_15 FROM @statement;
EXECUTE rename_columns_15;
DEALLOCATE PREPARE rename_columns_15;

SET @run := (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'PoliceRecord') > 0
  AND NOT (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'police_records') > 0;

SET @statement := IF(
  @run,
  'RENAME TABLE `PoliceRecord` TO `police_records`',
  'DO 0'
);

PREPARE rename_table_15 FROM @statement;
EXECUTE rename_table_15;
DEALLOCATE PREPARE rename_table_15;

-- `CriminalRecord` becomes `criminal_records`.

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'CriminalRecord' AND COLUMN_NAME = 'playerUniqueIdentifier') > 0;

SET @statement := IF(
  @run,
  'ALTER TABLE `CriminalRecord`
    RENAME COLUMN `playerUniqueIdentifier` TO `player_unique_identifier`,
    RENAME COLUMN `wantedLevel` TO `wanted_level`,
    RENAME COLUMN `createdAtEpochMs` TO `created_at_epoch_ms`',
  'DO 0'
);

PREPARE rename_columns_16 FROM @statement;
EXECUTE rename_columns_16;
DEALLOCATE PREPARE rename_columns_16;

SET @run := (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'CriminalRecord') > 0
  AND NOT (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'criminal_records') > 0;

SET @statement := IF(
  @run,
  'RENAME TABLE `CriminalRecord` TO `criminal_records`',
  'DO 0'
);

PREPARE rename_table_16 FROM @statement;
EXECUTE rename_table_16;
DEALLOCATE PREPARE rename_table_16;

-- `WantedLevelHistory` becomes `wanted_level_history`.

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'WantedLevelHistory' AND COLUMN_NAME = 'changeUuid') > 0;

SET @statement := IF(
  @run,
  'ALTER TABLE `WantedLevelHistory`
    RENAME COLUMN `changeUuid` TO `change_uuid`,
    RENAME COLUMN `criminalUniqueIdentifier` TO `criminal_unique_identifier`,
    RENAME COLUMN `changedAtEpochMs` TO `changed_at_epoch_ms`,
    RENAME COLUMN `previousWantedLevel` TO `previous_wanted_level`,
    RENAME COLUMN `newWantedLevel` TO `new_wanted_level`,
    RENAME COLUMN `actorIdentifier` TO `actor_identifier`,
    RENAME COLUMN `investigationUniqueIdentifier` TO `investigation_unique_identifier`,
    RENAME COLUMN `sentenceMinutes` TO `sentence_minutes`,
    RENAME COLUMN `removesChangeUuid` TO `removes_change_uuid`,
    RENAME COLUMN `fineCents` TO `fine_cents`,
    RENAME COLUMN `judgedWindowMs` TO `judged_window_ms`,
    RENAME COLUMN `judgedShare` TO `judged_share`,
    RENAME COLUMN `judgedDefendOthers` TO `judged_defend_others`,
    RENAME COLUMN `victimUniqueIdentifier` TO `victim_unique_identifier`',
  'DO 0'
);

PREPARE rename_columns_17 FROM @statement;
EXECUTE rename_columns_17;
DEALLOCATE PREPARE rename_columns_17;

SET @run := (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'WantedLevelHistory') > 0
  AND NOT (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wanted_level_history') > 0;

SET @statement := IF(
  @run,
  'RENAME TABLE `WantedLevelHistory` TO `wanted_level_history`',
  'DO 0'
);

PREPARE rename_table_17 FROM @statement;
EXECUTE rename_table_17;
DEALLOCATE PREPARE rename_table_17;

-- `CaptureHistory` becomes `capture_history`.

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'CaptureHistory' AND COLUMN_NAME = 'captureUuid') > 0;

SET @statement := IF(
  @run,
  'ALTER TABLE `CaptureHistory`
    RENAME COLUMN `captureUuid` TO `capture_uuid`,
    RENAME COLUMN `criminalUniqueIdentifier` TO `criminal_unique_identifier`,
    RENAME COLUMN `capturedAtEpochMs` TO `captured_at_epoch_ms`,
    RENAME COLUMN `wantedLevelAtCapture` TO `wanted_level_at_capture`,
    RENAME COLUMN `capturedByUniqueIdentifier` TO `captured_by_unique_identifier`',
  'DO 0'
);

PREPARE rename_columns_18 FROM @statement;
EXECUTE rename_columns_18;
DEALLOCATE PREPARE rename_columns_18;

SET @run := (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'CaptureHistory') > 0
  AND NOT (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'capture_history') > 0;

SET @statement := IF(
  @run,
  'RENAME TABLE `CaptureHistory` TO `capture_history`',
  'DO 0'
);

PREPARE rename_table_18 FROM @statement;
EXECUTE rename_table_18;
DEALLOCATE PREPARE rename_table_18;

-- `JailHistory` becomes `jail_history`.

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'JailHistory' AND COLUMN_NAME = 'changeUuid') > 0;

SET @statement := IF(
  @run,
  'ALTER TABLE `JailHistory`
    RENAME COLUMN `changeUuid` TO `change_uuid`,
    RENAME COLUMN `criminalUniqueIdentifier` TO `criminal_unique_identifier`,
    RENAME COLUMN `eventType` TO `event_type`,
    RENAME COLUMN `eventAtEpochMs` TO `event_at_epoch_ms`,
    RENAME COLUMN `actorIdentifier` TO `actor_identifier`,
    RENAME COLUMN `jailRegionIdentifier` TO `jail_region_identifier`,
    RENAME COLUMN `sentenceLengthMs` TO `sentence_length_ms`,
    RENAME COLUMN `releaseReason` TO `release_reason`,
    RENAME COLUMN `remainingMs` TO `remaining_ms`,
    RENAME COLUMN `checkpointAtEpochMs` TO `checkpoint_at_epoch_ms`',
  'DO 0'
);

PREPARE rename_columns_19 FROM @statement;
EXECUTE rename_columns_19;
DEALLOCATE PREPARE rename_columns_19;

SET @run := (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'JailHistory') > 0
  AND NOT (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'jail_history') > 0;

SET @statement := IF(
  @run,
  'RENAME TABLE `JailHistory` TO `jail_history`',
  'DO 0'
);

PREPARE rename_table_19 FROM @statement;
EXECUTE rename_table_19;
DEALLOCATE PREPARE rename_table_19;

-- `JailInventory` becomes `jail_inventory`.

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'JailInventory' AND COLUMN_NAME = 'jailChangeUuid') > 0;

SET @statement := IF(
  @run,
  'ALTER TABLE `JailInventory`
    RENAME COLUMN `jailChangeUuid` TO `jail_change_uuid`,
    RENAME COLUMN `playerUniqueIdentifier` TO `player_unique_identifier`,
    RENAME COLUMN `storageBytes` TO `storage_bytes`,
    RENAME COLUMN `armorBytes` TO `armor_bytes`,
    RENAME COLUMN `offHandBytes` TO `off_hand_bytes`,
    RENAME COLUMN `confiscatedAtEpochMs` TO `confiscated_at_epoch_ms`,
    RENAME COLUMN `releasedAtEpochMs` TO `released_at_epoch_ms`',
  'DO 0'
);

PREPARE rename_columns_20 FROM @statement;
EXECUTE rename_columns_20;
DEALLOCATE PREPARE rename_columns_20;

SET @run := (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'JailInventory') > 0
  AND NOT (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'jail_inventory') > 0;

SET @statement := IF(
  @run,
  'RENAME TABLE `JailInventory` TO `jail_inventory`',
  'DO 0'
);

PREPARE rename_table_20 FROM @statement;
EXECUTE rename_table_20;
DEALLOCATE PREPARE rename_table_20;

-- `FugitiveStatus` becomes `fugitive_status`.

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'FugitiveStatus' AND COLUMN_NAME = 'playerUniqueIdentifier') > 0;

SET @statement := IF(
  @run,
  'ALTER TABLE `FugitiveStatus`
    RENAME COLUMN `playerUniqueIdentifier` TO `player_unique_identifier`,
    RENAME COLUMN `timeAsFugitive` TO `time_as_fugitive`,
    RENAME COLUMN `isFugitive` TO `is_fugitive`',
  'DO 0'
);

PREPARE rename_columns_21 FROM @statement;
EXECUTE rename_columns_21;
DEALLOCATE PREPARE rename_columns_21;

SET @run := (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'FugitiveStatus') > 0
  AND NOT (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'fugitive_status') > 0;

SET @statement := IF(
  @run,
  'RENAME TABLE `FugitiveStatus` TO `fugitive_status`',
  'DO 0'
);

PREPARE rename_table_21 FROM @statement;
EXECUTE rename_table_21;
DEALLOCATE PREPARE rename_table_21;

-- `FineDebt` becomes `fine_debts`.

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'FineDebt' AND COLUMN_NAME = 'debtUuid') > 0;

SET @statement := IF(
  @run,
  'ALTER TABLE `FineDebt`
    RENAME COLUMN `debtUuid` TO `debt_uuid`,
    RENAME COLUMN `debtorUniqueIdentifier` TO `debtor_unique_identifier`,
    RENAME COLUMN `jailChangeUuid` TO `jail_change_uuid`,
    RENAME COLUMN `amountCents` TO `amount_cents`,
    RENAME COLUMN `paidCents` TO `paid_cents`,
    RENAME COLUMN `refundedCents` TO `refunded_cents`,
    RENAME COLUMN `leviedAtEpochMs` TO `levied_at_epoch_ms`,
    RENAME COLUMN `settledAtEpochMs` TO `settled_at_epoch_ms`,
    RENAME COLUMN `attemptNumber` TO `attempt_number`,
    RENAME COLUMN `pendingAttemptCents` TO `pending_attempt_cents`',
  'DO 0'
);

PREPARE rename_columns_22 FROM @statement;
EXECUTE rename_columns_22;
DEALLOCATE PREPARE rename_columns_22;

SET @run := (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'FineDebt') > 0
  AND NOT (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'fine_debts') > 0;

SET @statement := IF(
  @run,
  'RENAME TABLE `FineDebt` TO `fine_debts`',
  'DO 0'
);

PREPARE rename_table_22 FROM @statement;
EXECUTE rename_table_22;
DEALLOCATE PREPARE rename_table_22;

-- `PlayerSettings` becomes `player_settings`.

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'PlayerSettings' AND COLUMN_NAME = 'playerUniqueIdentifier') > 0;

SET @statement := IF(
  @run,
  'ALTER TABLE `PlayerSettings`
    RENAME COLUMN `playerUniqueIdentifier` TO `player_unique_identifier`,
    RENAME COLUMN `performanceMode` TO `performance_mode`,
    RENAME COLUMN `consentToKills` TO `consent_to_kills`',
  'DO 0'
);

PREPARE rename_columns_23 FROM @statement;
EXECUTE rename_columns_23;
DEALLOCATE PREPARE rename_columns_23;

SET @run := (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'PlayerSettings') > 0
  AND NOT (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'player_settings') > 0;

SET @statement := IF(
  @run,
  'RENAME TABLE `PlayerSettings` TO `player_settings`',
  'DO 0'
);

PREPARE rename_table_23 FROM @statement;
EXECUTE rename_table_23;
DEALLOCATE PREPARE rename_table_23;

-- `PlayerKillPair` becomes `player_kill_pairs`.

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'PlayerKillPair' AND COLUMN_NAME = 'pairUuid') > 0;

SET @statement := IF(
  @run,
  'ALTER TABLE `PlayerKillPair`
    RENAME COLUMN `pairUuid` TO `pair_uuid`,
    RENAME COLUMN `killerUniqueIdentifier` TO `killer_unique_identifier`,
    RENAME COLUMN `victimUniqueIdentifier` TO `victim_unique_identifier`,
    RENAME COLUMN `killCount` TO `kill_count`,
    RENAME COLUMN `lastDecayAtEpochMs` TO `last_decay_at_epoch_ms`',
  'DO 0'
);

PREPARE rename_columns_24 FROM @statement;
EXECUTE rename_columns_24;
DEALLOCATE PREPARE rename_columns_24;

SET @run := (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'PlayerKillPair') > 0
  AND NOT (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'player_kill_pairs') > 0;

SET @statement := IF(
  @run,
  'RENAME TABLE `PlayerKillPair` TO `player_kill_pairs`',
  'DO 0'
);

PREPARE rename_table_24 FROM @statement;
EXECUTE rename_table_24;
DEALLOCATE PREPARE rename_table_24;

-- `PlayerKillTotal` becomes `player_kill_totals`.

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'PlayerKillTotal' AND COLUMN_NAME = 'killerUniqueIdentifier') > 0;

SET @statement := IF(
  @run,
  'ALTER TABLE `PlayerKillTotal`
    RENAME COLUMN `killerUniqueIdentifier` TO `killer_unique_identifier`,
    RENAME COLUMN `killCount` TO `kill_count`,
    RENAME COLUMN `lastDecayAtEpochMs` TO `last_decay_at_epoch_ms`',
  'DO 0'
);

PREPARE rename_columns_25 FROM @statement;
EXECUTE rename_columns_25;
DEALLOCATE PREPARE rename_columns_25;

SET @run := (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'PlayerKillTotal') > 0
  AND NOT (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'player_kill_totals') > 0;

SET @statement := IF(
  @run,
  'RENAME TABLE `PlayerKillTotal` TO `player_kill_totals`',
  'DO 0'
);

PREPARE rename_table_25 FROM @statement;
EXECUTE rename_table_25;
DEALLOCATE PREPARE rename_table_25;

-- `ReplaySession` becomes `replay_sessions`.

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'ReplaySession' AND COLUMN_NAME = 'viewerUniqueIdentifier') > 0;

SET @statement := IF(
  @run,
  'ALTER TABLE `ReplaySession`
    RENAME COLUMN `viewerUniqueIdentifier` TO `viewer_unique_identifier`,
    RENAME COLUMN `investigationUniqueIdentifier` TO `investigation_unique_identifier`,
    RENAME COLUMN `worldUniqueIdentifier` TO `world_unique_identifier`,
    RENAME COLUMN `originalGamemode` TO `original_gamemode`,
    RENAME COLUMN `startedAtEpochMs` TO `started_at_epoch_ms`',
  'DO 0'
);

PREPARE rename_columns_26 FROM @statement;
EXECUTE rename_columns_26;
DEALLOCATE PREPARE rename_columns_26;

SET @run := (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'ReplaySession') > 0
  AND NOT (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'replay_sessions') > 0;

SET @statement := IF(
  @run,
  'RENAME TABLE `ReplaySession` TO `replay_sessions`',
  'DO 0'
);

PREPARE rename_table_26 FROM @statement;
EXECUTE rename_table_26;
DEALLOCATE PREPARE rename_table_26;

-- `JailInventoryOrphaned` becomes `jail_inventory_orphaned`.

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'JailInventoryOrphaned' AND COLUMN_NAME = 'jailChangeUuid') > 0;

SET @statement := IF(
  @run,
  'ALTER TABLE `JailInventoryOrphaned`
    RENAME COLUMN `jailChangeUuid` TO `jail_change_uuid`,
    RENAME COLUMN `playerUniqueIdentifier` TO `player_unique_identifier`,
    RENAME COLUMN `storageBytes` TO `storage_bytes`,
    RENAME COLUMN `armorBytes` TO `armor_bytes`,
    RENAME COLUMN `offHandBytes` TO `off_hand_bytes`,
    RENAME COLUMN `confiscatedAtEpochMs` TO `confiscated_at_epoch_ms`,
    RENAME COLUMN `releasedAtEpochMs` TO `released_at_epoch_ms`',
  'DO 0'
);

PREPARE rename_columns_27 FROM @statement;
EXECUTE rename_columns_27;
DEALLOCATE PREPARE rename_columns_27;

SET @run := (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'JailInventoryOrphaned') > 0
  AND NOT (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'jail_inventory_orphaned') > 0;

SET @statement := IF(
  @run,
  'RENAME TABLE `JailInventoryOrphaned` TO `jail_inventory_orphaned`',
  'DO 0'
);

PREPARE rename_table_27 FROM @statement;
EXECUTE rename_table_27;
DEALLOCATE PREPARE rename_table_27;

-- The jar from before V10 keeps its version in `schema_version`, and must not find a tenth step.
-- Both steps are guarded too: a second run finds the version table already back under its old name.

SET @run := (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'homelandsecurity_schema_version') > 0;

SET @statement := IF(
  @run,
  'DELETE FROM `homelandsecurity_schema_version` WHERE `version` >= 10',
  'DO 0'
);

PREPARE forget_version_10 FROM @statement;
EXECUTE forget_version_10;
DEALLOCATE PREPARE forget_version_10;

SET @run := (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'homelandsecurity_schema_version') > 0
  AND NOT (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'schema_version') > 0;

SET @statement := IF(
  @run,
  'RENAME TABLE `homelandsecurity_schema_version` TO `schema_version`',
  'DO 0'
);

PREPARE rename_version_table FROM @statement;
EXECUTE rename_version_table;
DEALLOCATE PREPARE rename_version_table;
