-- Every table and every column takes the name the network's plugins use: a table in PascalCase,
-- named for one row (`fights` becomes `Fight`), and a column in camelCase (`fight_start_epoch_ms`
-- becomes `fightStartEpochMs`). `murder-investigations` loses its hyphen with the rest, which was
-- the name V2 could not spell.
--
-- Nothing but names changes. No type, no key, no index name and no foreign key name is touched, and
-- no row is read or written: a table is renamed in place, and a column is renamed with RENAME
-- COLUMN, which keeps its definition. A column of one word (`status`, `reason`) keeps its name.
--
-- `jail_inventory_orphaned` is renamed too. No table creation makes it and no code reads it: V3 made it
-- to hold belongings it moved aside, and staff read it by hand.
--
-- Each table is two steps. The table is renamed when the old name is there and the new one is not.
-- Its columns are then renamed in one ALTER, when the table still has the first of the old names.
-- An ALTER changes all its columns or none, so one column says which state the table is in.
--
-- Written to be safe in all three states this can run against:
--   * a brand-new database, where the tables do not exist yet - migrations run before the tables
--     are created, and table creation uses the new names itself
--   * the old names, which is production
--   * the new names, in whole or in part, because DDL commits as it goes: a run that stopped
--     halfway is finished by the next boot
--
-- A jar from before this migration cannot read the database afterwards. The way back is
-- docs/database/V10-rollback.sql, which SchemaRenameIT runs.

-- `investigations` becomes `Investigation`.

SET @run := (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'investigations') > 0
  AND NOT (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'Investigation') > 0;

SET @statement := IF(
  @run,
  'RENAME TABLE `investigations` TO `Investigation`',
  'DO 0'
);

PREPARE rename_table_0 FROM @statement;
EXECUTE rename_table_0;
DEALLOCATE PREPARE rename_table_0;

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'Investigation' AND COLUMN_NAME = 'title_plain_text') > 0;

SET @statement := IF(
  @run,
  'ALTER TABLE `Investigation`
    RENAME COLUMN `title_plain_text` TO `titlePlainText`,
    RENAME COLUMN `created_at_epoch_ms` TO `createdAtEpochMs`,
    RENAME COLUMN `investigation_type` TO `investigationType`,
    RENAME COLUMN `investigation_unique_identifier` TO `investigationUniqueIdentifier`',
  'DO 0'
);

PREPARE rename_columns_0 FROM @statement;
EXECUTE rename_columns_0;
DEALLOCATE PREPARE rename_columns_0;

-- `record_voids` becomes `RecordVoid`.

SET @run := (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'record_voids') > 0
  AND NOT (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'RecordVoid') > 0;

SET @statement := IF(
  @run,
  'RENAME TABLE `record_voids` TO `RecordVoid`',
  'DO 0'
);

PREPARE rename_table_1 FROM @statement;
EXECUTE rename_table_1;
DEALLOCATE PREPARE rename_table_1;

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'RecordVoid' AND COLUMN_NAME = 'void_uuid') > 0;

SET @statement := IF(
  @run,
  'ALTER TABLE `RecordVoid`
    RENAME COLUMN `void_uuid` TO `voidUuid`,
    RENAME COLUMN `void_kind` TO `voidKind`,
    RENAME COLUMN `investigation_unique_identifier` TO `investigationUniqueIdentifier`,
    RENAME COLUMN `voided_at_epoch_ms` TO `voidedAtEpochMs`,
    RENAME COLUMN `voided_by_unique_identifier` TO `voidedByUniqueIdentifier`,
    RENAME COLUMN `records_erased` TO `recordsErased`,
    RENAME COLUMN `jailings_erased` TO `jailingsErased`,
    RENAME COLUMN `players_released` TO `playersReleased`,
    RENAME COLUMN `fine_cents_cancelled` TO `fineCentsCancelled`,
    RENAME COLUMN `reviewed_at_epoch_ms` TO `reviewedAtEpochMs`,
    RENAME COLUMN `reviewed_by_unique_identifier` TO `reviewedByUniqueIdentifier`',
  'DO 0'
);

PREPARE rename_columns_1 FROM @statement;
EXECUTE rename_columns_1;
DEALLOCATE PREPARE rename_columns_1;

-- `record_void_charges` becomes `RecordVoidCharge`.

SET @run := (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'record_void_charges') > 0
  AND NOT (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'RecordVoidCharge') > 0;

SET @statement := IF(
  @run,
  'RENAME TABLE `record_void_charges` TO `RecordVoidCharge`',
  'DO 0'
);

PREPARE rename_table_2 FROM @statement;
EXECUTE rename_table_2;
DEALLOCATE PREPARE rename_table_2;

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'RecordVoidCharge' AND COLUMN_NAME = 'change_uuid') > 0;

SET @statement := IF(
  @run,
  'ALTER TABLE `RecordVoidCharge`
    RENAME COLUMN `change_uuid` TO `changeUuid`,
    RENAME COLUMN `void_uuid` TO `voidUuid`,
    RENAME COLUMN `criminal_unique_identifier` TO `criminalUniqueIdentifier`,
    RENAME COLUMN `investigation_unique_identifier` TO `investigationUniqueIdentifier`,
    RENAME COLUMN `changed_at_epoch_ms` TO `changedAtEpochMs`,
    RENAME COLUMN `wanted_points` TO `wantedPoints`,
    RENAME COLUMN `sentence_minutes` TO `sentenceMinutes`,
    RENAME COLUMN `fine_cents` TO `fineCents`,
    RENAME COLUMN `judged_window_ms` TO `judgedWindowMs`,
    RENAME COLUMN `judged_share` TO `judgedShare`,
    RENAME COLUMN `judged_defend_others` TO `judgedDefendOthers`,
    RENAME COLUMN `victim_unique_identifier` TO `victimUniqueIdentifier`',
  'DO 0'
);

PREPARE rename_columns_2 FROM @statement;
EXECUTE rename_columns_2;
DEALLOCATE PREPARE rename_columns_2;

-- `investigation_scanner_locations` becomes `InvestigationScannerLocation`.

SET @run := (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'investigation_scanner_locations') > 0
  AND NOT (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'InvestigationScannerLocation') > 0;

SET @statement := IF(
  @run,
  'RENAME TABLE `investigation_scanner_locations` TO `InvestigationScannerLocation`',
  'DO 0'
);

PREPARE rename_table_3 FROM @statement;
EXECUTE rename_table_3;
DEALLOCATE PREPARE rename_table_3;

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'InvestigationScannerLocation' AND COLUMN_NAME = 'unique_identifier') > 0;

SET @statement := IF(
  @run,
  'ALTER TABLE `InvestigationScannerLocation`
    RENAME COLUMN `unique_identifier` TO `uniqueIdentifier`,
    RENAME COLUMN `x_coordinate` TO `xCoordinate`,
    RENAME COLUMN `y_coordinate` TO `yCoordinate`,
    RENAME COLUMN `z_coordinate` TO `zCoordinate`,
    RENAME COLUMN `world_unique_identifier` TO `worldUniqueIdentifier`',
  'DO 0'
);

PREPARE rename_columns_3 FROM @statement;
EXECUTE rename_columns_3;
DEALLOCATE PREPARE rename_columns_3;

-- `investigation_progress_sessions` becomes `InvestigationProgressSession`.

SET @run := (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'investigation_progress_sessions') > 0
  AND NOT (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'InvestigationProgressSession') > 0;

SET @statement := IF(
  @run,
  'RENAME TABLE `investigation_progress_sessions` TO `InvestigationProgressSession`',
  'DO 0'
);

PREPARE rename_table_4 FROM @statement;
EXECUTE rename_table_4;
DEALLOCATE PREPARE rename_table_4;

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'InvestigationProgressSession' AND COLUMN_NAME = 'session_id') > 0;

SET @statement := IF(
  @run,
  'ALTER TABLE `InvestigationProgressSession`
    RENAME COLUMN `session_id` TO `sessionId`,
    RENAME COLUMN `investigation_id` TO `investigationId`,
    RENAME COLUMN `detective_id` TO `detectiveId`,
    RENAME COLUMN `clues_found` TO `cluesFound`,
    RENAME COLUMN `started_at_epoch_ms` TO `startedAtEpochMs`,
    RENAME COLUMN `updated_at_epoch_ms` TO `updatedAtEpochMs`,
    RENAME COLUMN `ended_at_epoch_ms` TO `endedAtEpochMs`',
  'DO 0'
);

PREPARE rename_columns_4 FROM @statement;
EXECUTE rename_columns_4;
DEALLOCATE PREPARE rename_columns_4;

-- `investigation_session_clues` becomes `InvestigationSessionClue`.

SET @run := (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'investigation_session_clues') > 0
  AND NOT (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'InvestigationSessionClue') > 0;

SET @statement := IF(
  @run,
  'RENAME TABLE `investigation_session_clues` TO `InvestigationSessionClue`',
  'DO 0'
);

PREPARE rename_table_5 FROM @statement;
EXECUTE rename_table_5;
DEALLOCATE PREPARE rename_table_5;

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'InvestigationSessionClue' AND COLUMN_NAME = 'entry_id') > 0;

SET @statement := IF(
  @run,
  'ALTER TABLE `InvestigationSessionClue`
    RENAME COLUMN `entry_id` TO `entryId`,
    RENAME COLUMN `session_id` TO `sessionId`,
    RENAME COLUMN `clue_id` TO `clueId`,
    RENAME COLUMN `discovery_type` TO `discoveryType`,
    RENAME COLUMN `discovered_at_epoch_ms` TO `discoveredAtEpochMs`',
  'DO 0'
);

PREPARE rename_columns_5 FROM @statement;
EXECUTE rename_columns_5;
DEALLOCATE PREPARE rename_columns_5;

-- `investigation_session_awards` becomes `InvestigationSessionAward`.

SET @run := (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'investigation_session_awards') > 0
  AND NOT (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'InvestigationSessionAward') > 0;

SET @statement := IF(
  @run,
  'RENAME TABLE `investigation_session_awards` TO `InvestigationSessionAward`',
  'DO 0'
);

PREPARE rename_table_6 FROM @statement;
EXECUTE rename_table_6;
DEALLOCATE PREPARE rename_table_6;

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'InvestigationSessionAward' AND COLUMN_NAME = 'award_id') > 0;

SET @statement := IF(
  @run,
  'ALTER TABLE `InvestigationSessionAward`
    RENAME COLUMN `award_id` TO `awardId`,
    RENAME COLUMN `session_id` TO `sessionId`,
    RENAME COLUMN `awarded_at_epoch_ms` TO `awardedAtEpochMs`',
  'DO 0'
);

PREPARE rename_columns_6 FROM @statement;
EXECUTE rename_columns_6;
DEALLOCATE PREPARE rename_columns_6;

-- `fights` becomes `Fight`.

SET @run := (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'fights') > 0
  AND NOT (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'Fight') > 0;

SET @statement := IF(
  @run,
  'RENAME TABLE `fights` TO `Fight`',
  'DO 0'
);

PREPARE rename_table_7 FROM @statement;
EXECUTE rename_table_7;
DEALLOCATE PREPARE rename_table_7;

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'Fight' AND COLUMN_NAME = 'investigation_uuid') > 0;

SET @statement := IF(
  @run,
  'ALTER TABLE `Fight`
    RENAME COLUMN `investigation_uuid` TO `investigationUuid`,
    RENAME COLUMN `fight_unique_identifier` TO `fightUniqueIdentifier`,
    RENAME COLUMN `fight_start_epoch_ms` TO `fightStartEpochMs`,
    RENAME COLUMN `fight_end_epoch_ms` TO `fightEndEpochMs`',
  'DO 0'
);

PREPARE rename_columns_7 FROM @statement;
EXECUTE rename_columns_7;
DEALLOCATE PREPARE rename_columns_7;

-- `attacks` becomes `Attack`.

SET @run := (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'attacks') > 0
  AND NOT (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'Attack') > 0;

SET @statement := IF(
  @run,
  'RENAME TABLE `attacks` TO `Attack`',
  'DO 0'
);

PREPARE rename_table_8 FROM @statement;
EXECUTE rename_table_8;
DEALLOCATE PREPARE rename_table_8;

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'Attack' AND COLUMN_NAME = 'unique_identifier') > 0;

SET @statement := IF(
  @run,
  'ALTER TABLE `Attack`
    RENAME COLUMN `unique_identifier` TO `uniqueIdentifier`,
    RENAME COLUMN `investigation_uuid` TO `investigationUuid`,
    RENAME COLUMN `damage_type` TO `damageType`,
    RENAME COLUMN `timestamp_epoch_ms` TO `timestampEpochMs`,
    RENAME COLUMN `victim_uuid` TO `victimUuid`,
    RENAME COLUMN `attack_x_location` TO `attackXLocation`,
    RENAME COLUMN `attack_y_location` TO `attackYLocation`,
    RENAME COLUMN `attack_z_location` TO `attackZLocation`,
    RENAME COLUMN `was_hit` TO `wasHit`,
    RENAME COLUMN `was_lethal` TO `wasLethal`,
    RENAME COLUMN `attacker_uuid` TO `attackerUuid`,
    RENAME COLUMN `damager_entity_type` TO `damagerEntityType`,
    RENAME COLUMN `weapon_bytes` TO `weaponBytes`,
    RENAME COLUMN `projectile_bytes` TO `projectileBytes`,
    RENAME COLUMN `dealt_order` TO `dealtOrder`,
    RENAME COLUMN `answering_attacker_uuid` TO `answeringAttackerUuid`,
    RENAME COLUMN `answering_victim_uuid` TO `answeringVictimUuid`',
  'DO 0'
);

PREPARE rename_columns_8 FROM @statement;
EXECUTE rename_columns_8;
DEALLOCATE PREPARE rename_columns_8;

-- `step_in_notices` becomes `StepInNotice`.

SET @run := (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'step_in_notices') > 0
  AND NOT (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'StepInNotice') > 0;

SET @statement := IF(
  @run,
  'RENAME TABLE `step_in_notices` TO `StepInNotice`',
  'DO 0'
);

PREPARE rename_table_9 FROM @statement;
EXECUTE rename_table_9;
DEALLOCATE PREPARE rename_table_9;

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'StepInNotice' AND COLUMN_NAME = 'investigation_uuid') > 0;

SET @statement := IF(
  @run,
  'ALTER TABLE `StepInNotice`
    RENAME COLUMN `investigation_uuid` TO `investigationUuid`,
    RENAME COLUMN `attacker_uuid` TO `attackerUuid`,
    RENAME COLUMN `victim_uuid` TO `victimUuid`,
    RENAME COLUMN `bystander_uuid` TO `bystanderUuid`,
    RENAME COLUMN `told_at_epoch_ms` TO `toldAtEpochMs`',
  'DO 0'
);

PREPARE rename_columns_9 FROM @statement;
EXECUTE rename_columns_9;
DEALLOCATE PREPARE rename_columns_9;

-- `murder-investigations` becomes `MurderInvestigation`.

SET @run := (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'murder-investigations') > 0
  AND NOT (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'MurderInvestigation') > 0;

SET @statement := IF(
  @run,
  'RENAME TABLE `murder-investigations` TO `MurderInvestigation`',
  'DO 0'
);

PREPARE rename_table_10 FROM @statement;
EXECUTE rename_table_10;
DEALLOCATE PREPARE rename_table_10;

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'MurderInvestigation' AND COLUMN_NAME = 'investigation_unique_identifier') > 0;

SET @statement := IF(
  @run,
  'ALTER TABLE `MurderInvestigation`
    RENAME COLUMN `investigation_unique_identifier` TO `investigationUniqueIdentifier`,
    RENAME COLUMN `is_self_defence` TO `isSelfDefence`,
    RENAME COLUMN `corpse_clue_investigation_uuid` TO `corpseClueInvestigationUuid`,
    RENAME COLUMN `death_cause` TO `deathCause`',
  'DO 0'
);

PREPARE rename_columns_10 FROM @statement;
EXECUTE rename_columns_10;
DEALLOCATE PREPARE rename_columns_10;

-- `player_corpse_clues` becomes `PlayerCorpseClue`.

SET @run := (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'player_corpse_clues') > 0
  AND NOT (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'PlayerCorpseClue') > 0;

SET @statement := IF(
  @run,
  'RENAME TABLE `player_corpse_clues` TO `PlayerCorpseClue`',
  'DO 0'
);

PREPARE rename_table_11 FROM @statement;
EXECUTE rename_table_11;
DEALLOCATE PREPARE rename_table_11;

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'PlayerCorpseClue' AND COLUMN_NAME = 'key_name') > 0;

SET @statement := IF(
  @run,
  'ALTER TABLE `PlayerCorpseClue`
    RENAME COLUMN `key_name` TO `keyName`,
    RENAME COLUMN `investigation_uuid` TO `investigationUuid`,
    RENAME COLUMN `clue_unique_identifier` TO `clueUniqueIdentifier`,
    RENAME COLUMN `clue_type` TO `clueType`,
    RENAME COLUMN `world_unique_identifier` TO `worldUniqueIdentifier`,
    RENAME COLUMN `clue_x_location` TO `clueXLocation`,
    RENAME COLUMN `clue_y_location` TO `clueYLocation`,
    RENAME COLUMN `clue_z_location` TO `clueZLocation`,
    RENAME COLUMN `clue_yaw` TO `clueYaw`,
    RENAME COLUMN `clue_pitch` TO `cluePitch`,
    RENAME COLUMN `owner_entity_unique_identifier` TO `ownerEntityUniqueIdentifier`,
    RENAME COLUMN `time_of_death_epoch_ms` TO `timeOfDeathEpochMs`,
    RENAME COLUMN `skin_value` TO `skinValue`,
    RENAME COLUMN `skin_signature` TO `skinSignature`',
  'DO 0'
);

PREPARE rename_columns_11 FROM @statement;
EXECUTE rename_columns_11;
DEALLOCATE PREPARE rename_columns_11;

-- `tameable_corpse_clues` becomes `TameableCorpseClue`.

SET @run := (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'tameable_corpse_clues') > 0
  AND NOT (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'TameableCorpseClue') > 0;

SET @statement := IF(
  @run,
  'RENAME TABLE `tameable_corpse_clues` TO `TameableCorpseClue`',
  'DO 0'
);

PREPARE rename_table_12 FROM @statement;
EXECUTE rename_table_12;
DEALLOCATE PREPARE rename_table_12;

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'TameableCorpseClue' AND COLUMN_NAME = 'key_name') > 0;

SET @statement := IF(
  @run,
  'ALTER TABLE `TameableCorpseClue`
    RENAME COLUMN `key_name` TO `keyName`,
    RENAME COLUMN `investigation_uuid` TO `investigationUuid`,
    RENAME COLUMN `clue_unique_identifier` TO `clueUniqueIdentifier`,
    RENAME COLUMN `clue_type` TO `clueType`,
    RENAME COLUMN `world_unique_identifier` TO `worldUniqueIdentifier`,
    RENAME COLUMN `clue_x_location` TO `clueXLocation`,
    RENAME COLUMN `clue_y_location` TO `clueYLocation`,
    RENAME COLUMN `clue_z_location` TO `clueZLocation`,
    RENAME COLUMN `clue_yaw` TO `clueYaw`,
    RENAME COLUMN `clue_pitch` TO `cluePitch`,
    RENAME COLUMN `owner_entity_unique_identifier` TO `ownerEntityUniqueIdentifier`,
    RENAME COLUMN `time_of_death_epoch_ms` TO `timeOfDeathEpochMs`,
    RENAME COLUMN `entity_uuid` TO `entityUuid`,
    RENAME COLUMN `entity_type` TO `entityType`,
    RENAME COLUMN `tameable_owner_uuid` TO `tameableOwnerUuid`,
    RENAME COLUMN `pet_serialized_component_name` TO `petSerializedComponentName`,
    RENAME COLUMN `collar_color` TO `collarColor`',
  'DO 0'
);

PREPARE rename_columns_12 FROM @statement;
EXECUTE rename_columns_12;
DEALLOCATE PREPARE rename_columns_12;

-- `item_clues` becomes `ItemClue`.

SET @run := (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'item_clues') > 0
  AND NOT (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'ItemClue') > 0;

SET @statement := IF(
  @run,
  'RENAME TABLE `item_clues` TO `ItemClue`',
  'DO 0'
);

PREPARE rename_table_13 FROM @statement;
EXECUTE rename_table_13;
DEALLOCATE PREPARE rename_table_13;

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'ItemClue' AND COLUMN_NAME = 'key_name') > 0;

SET @statement := IF(
  @run,
  'ALTER TABLE `ItemClue`
    RENAME COLUMN `key_name` TO `keyName`,
    RENAME COLUMN `investigation_uuid` TO `investigationUuid`,
    RENAME COLUMN `clue_unique_identifier` TO `clueUniqueIdentifier`,
    RENAME COLUMN `clue_type` TO `clueType`,
    RENAME COLUMN `world_unique_identifier` TO `worldUniqueIdentifier`,
    RENAME COLUMN `clue_x_location` TO `clueXLocation`,
    RENAME COLUMN `clue_y_location` TO `clueYLocation`,
    RENAME COLUMN `clue_z_location` TO `clueZLocation`,
    RENAME COLUMN `clue_yaw` TO `clueYaw`,
    RENAME COLUMN `clue_pitch` TO `cluePitch`,
    RENAME COLUMN `owner_uuid` TO `ownerUuid`,
    RENAME COLUMN `item_bytes` TO `itemBytes`',
  'DO 0'
);

PREPARE rename_columns_13 FROM @statement;
EXECUTE rename_columns_13;
DEALLOCATE PREPARE rename_columns_13;

-- `investigation_detectives` becomes `InvestigationDetective`.

SET @run := (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'investigation_detectives') > 0
  AND NOT (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'InvestigationDetective') > 0;

SET @statement := IF(
  @run,
  'RENAME TABLE `investigation_detectives` TO `InvestigationDetective`',
  'DO 0'
);

PREPARE rename_table_14 FROM @statement;
EXECUTE rename_table_14;
DEALLOCATE PREPARE rename_table_14;

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'InvestigationDetective' AND COLUMN_NAME = 'assignment_unique_identifier') > 0;

SET @statement := IF(
  @run,
  'ALTER TABLE `InvestigationDetective`
    RENAME COLUMN `assignment_unique_identifier` TO `assignmentUniqueIdentifier`,
    RENAME COLUMN `investigation_unique_identifier` TO `investigationUniqueIdentifier`,
    RENAME COLUMN `detective_unique_identifier` TO `detectiveUniqueIdentifier`',
  'DO 0'
);

PREPARE rename_columns_14 FROM @statement;
EXECUTE rename_columns_14;
DEALLOCATE PREPARE rename_columns_14;

-- `police_records` becomes `PoliceRecord`.

SET @run := (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'police_records') > 0
  AND NOT (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'PoliceRecord') > 0;

SET @statement := IF(
  @run,
  'RENAME TABLE `police_records` TO `PoliceRecord`',
  'DO 0'
);

PREPARE rename_table_15 FROM @statement;
EXECUTE rename_table_15;
DEALLOCATE PREPARE rename_table_15;

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'PoliceRecord' AND COLUMN_NAME = 'player_unique_identifier') > 0;

SET @statement := IF(
  @run,
  'ALTER TABLE `PoliceRecord`
    RENAME COLUMN `player_unique_identifier` TO `playerUniqueIdentifier`,
    RENAME COLUMN `created_at_epoch_ms` TO `createdAtEpochMs`',
  'DO 0'
);

PREPARE rename_columns_15 FROM @statement;
EXECUTE rename_columns_15;
DEALLOCATE PREPARE rename_columns_15;

-- `criminal_records` becomes `CriminalRecord`.

SET @run := (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'criminal_records') > 0
  AND NOT (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'CriminalRecord') > 0;

SET @statement := IF(
  @run,
  'RENAME TABLE `criminal_records` TO `CriminalRecord`',
  'DO 0'
);

PREPARE rename_table_16 FROM @statement;
EXECUTE rename_table_16;
DEALLOCATE PREPARE rename_table_16;

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'CriminalRecord' AND COLUMN_NAME = 'player_unique_identifier') > 0;

SET @statement := IF(
  @run,
  'ALTER TABLE `CriminalRecord`
    RENAME COLUMN `player_unique_identifier` TO `playerUniqueIdentifier`,
    RENAME COLUMN `wanted_level` TO `wantedLevel`,
    RENAME COLUMN `created_at_epoch_ms` TO `createdAtEpochMs`',
  'DO 0'
);

PREPARE rename_columns_16 FROM @statement;
EXECUTE rename_columns_16;
DEALLOCATE PREPARE rename_columns_16;

-- `wanted_level_history` becomes `WantedLevelHistory`.

SET @run := (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'wanted_level_history') > 0
  AND NOT (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'WantedLevelHistory') > 0;

SET @statement := IF(
  @run,
  'RENAME TABLE `wanted_level_history` TO `WantedLevelHistory`',
  'DO 0'
);

PREPARE rename_table_17 FROM @statement;
EXECUTE rename_table_17;
DEALLOCATE PREPARE rename_table_17;

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'WantedLevelHistory' AND COLUMN_NAME = 'change_uuid') > 0;

SET @statement := IF(
  @run,
  'ALTER TABLE `WantedLevelHistory`
    RENAME COLUMN `change_uuid` TO `changeUuid`,
    RENAME COLUMN `criminal_unique_identifier` TO `criminalUniqueIdentifier`,
    RENAME COLUMN `changed_at_epoch_ms` TO `changedAtEpochMs`,
    RENAME COLUMN `previous_wanted_level` TO `previousWantedLevel`,
    RENAME COLUMN `new_wanted_level` TO `newWantedLevel`,
    RENAME COLUMN `actor_identifier` TO `actorIdentifier`,
    RENAME COLUMN `investigation_unique_identifier` TO `investigationUniqueIdentifier`,
    RENAME COLUMN `sentence_minutes` TO `sentenceMinutes`,
    RENAME COLUMN `removes_change_uuid` TO `removesChangeUuid`,
    RENAME COLUMN `fine_cents` TO `fineCents`,
    RENAME COLUMN `judged_window_ms` TO `judgedWindowMs`,
    RENAME COLUMN `judged_share` TO `judgedShare`,
    RENAME COLUMN `judged_defend_others` TO `judgedDefendOthers`,
    RENAME COLUMN `victim_unique_identifier` TO `victimUniqueIdentifier`',
  'DO 0'
);

PREPARE rename_columns_17 FROM @statement;
EXECUTE rename_columns_17;
DEALLOCATE PREPARE rename_columns_17;

-- `capture_history` becomes `CaptureHistory`.

SET @run := (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'capture_history') > 0
  AND NOT (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'CaptureHistory') > 0;

SET @statement := IF(
  @run,
  'RENAME TABLE `capture_history` TO `CaptureHistory`',
  'DO 0'
);

PREPARE rename_table_18 FROM @statement;
EXECUTE rename_table_18;
DEALLOCATE PREPARE rename_table_18;

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'CaptureHistory' AND COLUMN_NAME = 'capture_uuid') > 0;

SET @statement := IF(
  @run,
  'ALTER TABLE `CaptureHistory`
    RENAME COLUMN `capture_uuid` TO `captureUuid`,
    RENAME COLUMN `criminal_unique_identifier` TO `criminalUniqueIdentifier`,
    RENAME COLUMN `captured_at_epoch_ms` TO `capturedAtEpochMs`,
    RENAME COLUMN `wanted_level_at_capture` TO `wantedLevelAtCapture`,
    RENAME COLUMN `captured_by_unique_identifier` TO `capturedByUniqueIdentifier`',
  'DO 0'
);

PREPARE rename_columns_18 FROM @statement;
EXECUTE rename_columns_18;
DEALLOCATE PREPARE rename_columns_18;

-- `jail_history` becomes `JailHistory`.

SET @run := (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'jail_history') > 0
  AND NOT (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'JailHistory') > 0;

SET @statement := IF(
  @run,
  'RENAME TABLE `jail_history` TO `JailHistory`',
  'DO 0'
);

PREPARE rename_table_19 FROM @statement;
EXECUTE rename_table_19;
DEALLOCATE PREPARE rename_table_19;

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'JailHistory' AND COLUMN_NAME = 'change_uuid') > 0;

SET @statement := IF(
  @run,
  'ALTER TABLE `JailHistory`
    RENAME COLUMN `change_uuid` TO `changeUuid`,
    RENAME COLUMN `criminal_unique_identifier` TO `criminalUniqueIdentifier`,
    RENAME COLUMN `event_type` TO `eventType`,
    RENAME COLUMN `event_at_epoch_ms` TO `eventAtEpochMs`,
    RENAME COLUMN `actor_identifier` TO `actorIdentifier`,
    RENAME COLUMN `jail_region_identifier` TO `jailRegionIdentifier`,
    RENAME COLUMN `sentence_length_ms` TO `sentenceLengthMs`,
    RENAME COLUMN `release_reason` TO `releaseReason`,
    RENAME COLUMN `remaining_ms` TO `remainingMs`,
    RENAME COLUMN `checkpoint_at_epoch_ms` TO `checkpointAtEpochMs`',
  'DO 0'
);

PREPARE rename_columns_19 FROM @statement;
EXECUTE rename_columns_19;
DEALLOCATE PREPARE rename_columns_19;

-- `jail_inventory` becomes `JailInventory`.

SET @run := (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'jail_inventory') > 0
  AND NOT (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'JailInventory') > 0;

SET @statement := IF(
  @run,
  'RENAME TABLE `jail_inventory` TO `JailInventory`',
  'DO 0'
);

PREPARE rename_table_20 FROM @statement;
EXECUTE rename_table_20;
DEALLOCATE PREPARE rename_table_20;

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'JailInventory' AND COLUMN_NAME = 'jail_change_uuid') > 0;

SET @statement := IF(
  @run,
  'ALTER TABLE `JailInventory`
    RENAME COLUMN `jail_change_uuid` TO `jailChangeUuid`,
    RENAME COLUMN `player_unique_identifier` TO `playerUniqueIdentifier`,
    RENAME COLUMN `storage_bytes` TO `storageBytes`,
    RENAME COLUMN `armor_bytes` TO `armorBytes`,
    RENAME COLUMN `off_hand_bytes` TO `offHandBytes`,
    RENAME COLUMN `confiscated_at_epoch_ms` TO `confiscatedAtEpochMs`,
    RENAME COLUMN `released_at_epoch_ms` TO `releasedAtEpochMs`',
  'DO 0'
);

PREPARE rename_columns_20 FROM @statement;
EXECUTE rename_columns_20;
DEALLOCATE PREPARE rename_columns_20;

-- `fugitive_status` becomes `FugitiveStatus`.

SET @run := (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'fugitive_status') > 0
  AND NOT (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'FugitiveStatus') > 0;

SET @statement := IF(
  @run,
  'RENAME TABLE `fugitive_status` TO `FugitiveStatus`',
  'DO 0'
);

PREPARE rename_table_21 FROM @statement;
EXECUTE rename_table_21;
DEALLOCATE PREPARE rename_table_21;

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'FugitiveStatus' AND COLUMN_NAME = 'player_unique_identifier') > 0;

SET @statement := IF(
  @run,
  'ALTER TABLE `FugitiveStatus`
    RENAME COLUMN `player_unique_identifier` TO `playerUniqueIdentifier`,
    RENAME COLUMN `time_as_fugitive` TO `timeAsFugitive`,
    RENAME COLUMN `is_fugitive` TO `isFugitive`',
  'DO 0'
);

PREPARE rename_columns_21 FROM @statement;
EXECUTE rename_columns_21;
DEALLOCATE PREPARE rename_columns_21;

-- `fine_debts` becomes `FineDebt`.

SET @run := (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'fine_debts') > 0
  AND NOT (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'FineDebt') > 0;

SET @statement := IF(
  @run,
  'RENAME TABLE `fine_debts` TO `FineDebt`',
  'DO 0'
);

PREPARE rename_table_22 FROM @statement;
EXECUTE rename_table_22;
DEALLOCATE PREPARE rename_table_22;

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'FineDebt' AND COLUMN_NAME = 'debt_uuid') > 0;

SET @statement := IF(
  @run,
  'ALTER TABLE `FineDebt`
    RENAME COLUMN `debt_uuid` TO `debtUuid`,
    RENAME COLUMN `debtor_unique_identifier` TO `debtorUniqueIdentifier`,
    RENAME COLUMN `jail_change_uuid` TO `jailChangeUuid`,
    RENAME COLUMN `amount_cents` TO `amountCents`,
    RENAME COLUMN `paid_cents` TO `paidCents`,
    RENAME COLUMN `refunded_cents` TO `refundedCents`,
    RENAME COLUMN `levied_at_epoch_ms` TO `leviedAtEpochMs`,
    RENAME COLUMN `settled_at_epoch_ms` TO `settledAtEpochMs`,
    RENAME COLUMN `attempt_number` TO `attemptNumber`,
    RENAME COLUMN `pending_attempt_cents` TO `pendingAttemptCents`',
  'DO 0'
);

PREPARE rename_columns_22 FROM @statement;
EXECUTE rename_columns_22;
DEALLOCATE PREPARE rename_columns_22;

-- `player_settings` becomes `PlayerSettings`.

SET @run := (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'player_settings') > 0
  AND NOT (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'PlayerSettings') > 0;

SET @statement := IF(
  @run,
  'RENAME TABLE `player_settings` TO `PlayerSettings`',
  'DO 0'
);

PREPARE rename_table_23 FROM @statement;
EXECUTE rename_table_23;
DEALLOCATE PREPARE rename_table_23;

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'PlayerSettings' AND COLUMN_NAME = 'player_unique_identifier') > 0;

SET @statement := IF(
  @run,
  'ALTER TABLE `PlayerSettings`
    RENAME COLUMN `player_unique_identifier` TO `playerUniqueIdentifier`,
    RENAME COLUMN `performance_mode` TO `performanceMode`,
    RENAME COLUMN `consent_to_kills` TO `consentToKills`',
  'DO 0'
);

PREPARE rename_columns_23 FROM @statement;
EXECUTE rename_columns_23;
DEALLOCATE PREPARE rename_columns_23;

-- `player_kill_pairs` becomes `PlayerKillPair`.

SET @run := (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'player_kill_pairs') > 0
  AND NOT (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'PlayerKillPair') > 0;

SET @statement := IF(
  @run,
  'RENAME TABLE `player_kill_pairs` TO `PlayerKillPair`',
  'DO 0'
);

PREPARE rename_table_24 FROM @statement;
EXECUTE rename_table_24;
DEALLOCATE PREPARE rename_table_24;

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'PlayerKillPair' AND COLUMN_NAME = 'pair_uuid') > 0;

SET @statement := IF(
  @run,
  'ALTER TABLE `PlayerKillPair`
    RENAME COLUMN `pair_uuid` TO `pairUuid`,
    RENAME COLUMN `killer_unique_identifier` TO `killerUniqueIdentifier`,
    RENAME COLUMN `victim_unique_identifier` TO `victimUniqueIdentifier`,
    RENAME COLUMN `kill_count` TO `killCount`,
    RENAME COLUMN `last_decay_at_epoch_ms` TO `lastDecayAtEpochMs`',
  'DO 0'
);

PREPARE rename_columns_24 FROM @statement;
EXECUTE rename_columns_24;
DEALLOCATE PREPARE rename_columns_24;

-- `player_kill_totals` becomes `PlayerKillTotal`.

SET @run := (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'player_kill_totals') > 0
  AND NOT (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'PlayerKillTotal') > 0;

SET @statement := IF(
  @run,
  'RENAME TABLE `player_kill_totals` TO `PlayerKillTotal`',
  'DO 0'
);

PREPARE rename_table_25 FROM @statement;
EXECUTE rename_table_25;
DEALLOCATE PREPARE rename_table_25;

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'PlayerKillTotal' AND COLUMN_NAME = 'killer_unique_identifier') > 0;

SET @statement := IF(
  @run,
  'ALTER TABLE `PlayerKillTotal`
    RENAME COLUMN `killer_unique_identifier` TO `killerUniqueIdentifier`,
    RENAME COLUMN `kill_count` TO `killCount`,
    RENAME COLUMN `last_decay_at_epoch_ms` TO `lastDecayAtEpochMs`',
  'DO 0'
);

PREPARE rename_columns_25 FROM @statement;
EXECUTE rename_columns_25;
DEALLOCATE PREPARE rename_columns_25;

-- `replay_sessions` becomes `ReplaySession`.

SET @run := (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'replay_sessions') > 0
  AND NOT (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'ReplaySession') > 0;

SET @statement := IF(
  @run,
  'RENAME TABLE `replay_sessions` TO `ReplaySession`',
  'DO 0'
);

PREPARE rename_table_26 FROM @statement;
EXECUTE rename_table_26;
DEALLOCATE PREPARE rename_table_26;

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'ReplaySession' AND COLUMN_NAME = 'viewer_unique_identifier') > 0;

SET @statement := IF(
  @run,
  'ALTER TABLE `ReplaySession`
    RENAME COLUMN `viewer_unique_identifier` TO `viewerUniqueIdentifier`,
    RENAME COLUMN `investigation_unique_identifier` TO `investigationUniqueIdentifier`,
    RENAME COLUMN `world_unique_identifier` TO `worldUniqueIdentifier`,
    RENAME COLUMN `original_gamemode` TO `originalGamemode`,
    RENAME COLUMN `started_at_epoch_ms` TO `startedAtEpochMs`',
  'DO 0'
);

PREPARE rename_columns_26 FROM @statement;
EXECUTE rename_columns_26;
DEALLOCATE PREPARE rename_columns_26;

-- `jail_inventory_orphaned` becomes `JailInventoryOrphaned`.

SET @run := (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'jail_inventory_orphaned') > 0
  AND NOT (SELECT COUNT(*) FROM information_schema.TABLES WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'JailInventoryOrphaned') > 0;

SET @statement := IF(
  @run,
  'RENAME TABLE `jail_inventory_orphaned` TO `JailInventoryOrphaned`',
  'DO 0'
);

PREPARE rename_table_27 FROM @statement;
EXECUTE rename_table_27;
DEALLOCATE PREPARE rename_table_27;

SET @run := (SELECT COUNT(*) FROM information_schema.COLUMNS WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 'JailInventoryOrphaned' AND COLUMN_NAME = 'jail_change_uuid') > 0;

SET @statement := IF(
  @run,
  'ALTER TABLE `JailInventoryOrphaned`
    RENAME COLUMN `jail_change_uuid` TO `jailChangeUuid`,
    RENAME COLUMN `player_unique_identifier` TO `playerUniqueIdentifier`,
    RENAME COLUMN `storage_bytes` TO `storageBytes`,
    RENAME COLUMN `armor_bytes` TO `armorBytes`,
    RENAME COLUMN `off_hand_bytes` TO `offHandBytes`,
    RENAME COLUMN `confiscated_at_epoch_ms` TO `confiscatedAtEpochMs`,
    RENAME COLUMN `released_at_epoch_ms` TO `releasedAtEpochMs`',
  'DO 0'
);

PREPARE rename_columns_27 FROM @statement;
EXECUTE rename_columns_27;
DEALLOCATE PREPARE rename_columns_27;
