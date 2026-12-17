-- Every table the plugin uses, created at boot after the migrations have run.
--
-- CREATE TABLE IF NOT EXISTS does nothing to a table that already exists, so changing a table here
-- reaches new servers only. A change to an existing table also needs a migration under sql/migrations/
-- and a MigrationStep in HomelandSecuritySchemaMigrator.STEPS. SchemaSnapshotTest holds these
-- statements to platform/paper-plugin/src/test/resources/schema/expected-schema.sql, so a change shows up in review.
--
-- Parents come before their children: MySQL refuses a foreign key to a table that does not exist
-- yet. Statements end with a semicolon at the end of a line; SchemaScript splits on that.

CREATE TABLE IF NOT EXISTS `Investigation` (
  `titlePlainText` VARCHAR(256) NOT NULL,
  `status` VARCHAR(36) NOT NULL,
  `createdAtEpochMs` BIGINT NOT NULL,
  `investigationType` VARCHAR(36) NOT NULL,
  `investigationUniqueIdentifier` VARCHAR(36) NOT NULL,
  KEY `idx_investigations_investigation_type` (`investigationType`),
  PRIMARY KEY (`investigationUniqueIdentifier`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `RecordVoid` (
  `voidUuid` VARCHAR(36) NOT NULL,
  `voidKind` VARCHAR(16) NOT NULL,
  `investigationUniqueIdentifier` VARCHAR(36),
  `voidedAtEpochMs` BIGINT NOT NULL,
  `voidedByUniqueIdentifier` VARCHAR(36) NOT NULL,
  `reason` TEXT NOT NULL,
  `recordsErased` BOOLEAN NOT NULL,
  `jailingsErased` INT NOT NULL,
  `playersReleased` INT NOT NULL,
  `fineCentsCancelled` BIGINT NOT NULL,
  `reviewedAtEpochMs` BIGINT,
  `reviewedByUniqueIdentifier` VARCHAR(36),
  PRIMARY KEY (`voidUuid`),
  KEY `idx_record_voids_investigation_unique_identifier` (`investigationUniqueIdentifier`),
  CONSTRAINT `fk_record_voids_investigation_unique_identifier` FOREIGN KEY (`investigationUniqueIdentifier`) REFERENCES `Investigation` (`investigationUniqueIdentifier`) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `RecordVoidCharge` (
  `changeUuid` VARCHAR(36) NOT NULL,
  `voidUuid` VARCHAR(36) NOT NULL,
  `criminalUniqueIdentifier` VARCHAR(36) NOT NULL,
  `investigationUniqueIdentifier` VARCHAR(36),
  `changedAtEpochMs` BIGINT NOT NULL,
  `wantedPoints` INT NOT NULL,
  `sentenceMinutes` INT,
  `fineCents` BIGINT,
  `reason` TEXT,
  `judgedWindowMs` BIGINT,
  `judgedShare` DOUBLE,
  `judgedDefendOthers` BOOLEAN,
  `judgedStepInGraceMs` BIGINT,
  `victimUniqueIdentifier` VARCHAR(36),
  PRIMARY KEY (`changeUuid`),
  KEY `idx_record_void_charges_void_uuid` (`voidUuid`),
  CONSTRAINT `fk_record_void_charges_void_uuid` FOREIGN KEY (`voidUuid`) REFERENCES `RecordVoid` (`voidUuid`) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `InvestigationScannerLocation` (
  `uniqueIdentifier` VARCHAR(36) NOT NULL,
  `xCoordinate` INT NOT NULL,
  `yCoordinate` INT NOT NULL,
  `zCoordinate` INT NOT NULL,
  `worldUniqueIdentifier` VARCHAR(36) NOT NULL,
  PRIMARY KEY (`uniqueIdentifier`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `InvestigationProgressSession` (
  `sessionId` VARCHAR(36) NOT NULL,
  `investigationId` VARCHAR(36) NOT NULL,
  `detectiveId` VARCHAR(36) NOT NULL,
  `points` INT NOT NULL,
  `cluesFound` INT NOT NULL,
  `status` VARCHAR(32) NOT NULL,
  `startedAtEpochMs` BIGINT NOT NULL,
  `updatedAtEpochMs` BIGINT NOT NULL,
  `endedAtEpochMs` BIGINT,
  PRIMARY KEY (`sessionId`),
  KEY `idx_investigation_progress_sessions_investigation_id` (`investigationId`),
  KEY `idx_investigation_progress_sessions_detective_id` (`detectiveId`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `InvestigationSessionClue` (
  `entryId` VARCHAR(36) NOT NULL,
  `sessionId` VARCHAR(36) NOT NULL,
  `clueId` VARCHAR(36) NOT NULL,
  `discoveryType` VARCHAR(16) NOT NULL,
  `discoveredAtEpochMs` BIGINT NOT NULL,
  PRIMARY KEY (`entryId`),
  KEY `idx_investigation_session_clues_session_id` (`sessionId`),
  KEY `idx_investigation_session_clues_clue_id` (`clueId`),
  KEY `idx_investigation_session_clues_discovery_type` (`discoveryType`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `InvestigationSessionAward` (
  `awardId` VARCHAR(36) NOT NULL,
  `sessionId` VARCHAR(36) NOT NULL,
  `amount` INT NOT NULL,
  `reason` VARCHAR(255),
  `awardedAtEpochMs` BIGINT NOT NULL,
  PRIMARY KEY (`awardId`),
  KEY `idx_investigation_session_awards_session_id` (`sessionId`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `Fight` (
  `investigationUuid` VARCHAR(36) NOT NULL,
  `fightUniqueIdentifier` VARCHAR(36) NOT NULL,
  `fightStartEpochMs` BIGINT NOT NULL,
  `fightEndEpochMs` BIGINT NOT NULL,
  CONSTRAINT `fk_fights_investigation_uuid` FOREIGN KEY (`investigationUuid`) REFERENCES `Investigation` (`investigationUniqueIdentifier`) ON DELETE CASCADE ON UPDATE CASCADE,
  KEY `idx_fights_investigation_uuid` (`investigationUuid`),
  PRIMARY KEY (`fightUniqueIdentifier`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `Attack` (
  `uniqueIdentifier` VARCHAR(36) NOT NULL,
  `investigationUuid` VARCHAR(36) NOT NULL,
  `damageType` VARCHAR(64) NOT NULL,
  `timestampEpochMs` BIGINT NOT NULL,
  `victimUuid` VARCHAR(36) NOT NULL,
  `world` VARCHAR(64) NOT NULL,
  `attackXLocation` DOUBLE NOT NULL,
  `attackYLocation` DOUBLE NOT NULL,
  `attackZLocation` DOUBLE NOT NULL,
  `wasHit` BOOLEAN NOT NULL,
  `damage` DOUBLE NOT NULL,
  `wasLethal` BOOLEAN NOT NULL,
  `attackerUuid` VARCHAR(36),
  `damagerEntityType` VARCHAR(64),
  `weaponBytes` BLOB,
  `projectileBytes` BLOB,
  `distance` DOUBLE,
  `yaw` DOUBLE,
  `pitch` DOUBLE,
  `dealtOrder` INT,
  `answeringAttackerUuid` VARCHAR(36),
  `answeringVictimUuid` VARCHAR(36),
  `lawfulness` VARCHAR(16),
  `attackerLife` INT,
  `victimSideLife` INT,
  PRIMARY KEY (`uniqueIdentifier`),
  CONSTRAINT `fk_attacks_investigation_uuid` FOREIGN KEY (`investigationUuid`) REFERENCES `Investigation` (`investigationUniqueIdentifier`) ON DELETE CASCADE ON UPDATE CASCADE,
  KEY `idx_attacks_investigation_uuid` (`investigationUuid`),
  KEY `idx_attacks_damage_type` (`damageType`),
  KEY `idx_attacks_victim_uuid` (`victimUuid`),
  KEY `idx_attacks_attacker_uuid` (`attackerUuid`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `StepInNotice` (
  `investigationUuid` VARCHAR(36) NOT NULL,
  `attackerUuid` VARCHAR(36) NOT NULL,
  `victimUuid` VARCHAR(36) NOT NULL,
  `bystanderUuid` VARCHAR(36) NOT NULL,
  `toldAtEpochMs` BIGINT NOT NULL,
  `attackerLife` INT,
  `victimLife` INT,
  `bystanderLife` INT,
  PRIMARY KEY (`investigationUuid`, `attackerUuid`, `victimUuid`, `bystanderUuid`, `toldAtEpochMs`),
  CONSTRAINT `fk_step_in_notices_investigation_uuid` FOREIGN KEY (`investigationUuid`) REFERENCES `Investigation` (`investigationUniqueIdentifier`) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `MurderInvestigation` (
  `investigationUniqueIdentifier` VARCHAR(36) NOT NULL,
  `isSelfDefence` BOOLEAN NOT NULL,
  `corpseClueInvestigationUuid` VARCHAR(36),
  `deathCause` VARCHAR(128) NOT NULL,
  PRIMARY KEY (`investigationUniqueIdentifier`),
  CONSTRAINT `fk_murder-investigations_investigation_unique_identifier` FOREIGN KEY (`investigationUniqueIdentifier`) REFERENCES `Investigation` (`investigationUniqueIdentifier`) ON DELETE CASCADE ON UPDATE CASCADE,
  KEY `idx_murder-investigations_investigation_unique_identifier` (`investigationUniqueIdentifier`),
  KEY `idx_murder-investigations_corpse_clue_investigation_uuid` (`corpseClueInvestigationUuid`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `PlayerCorpseClue` (
  `keyName` VARCHAR(128) NOT NULL,
  `namespace` VARCHAR(64) NOT NULL,
  `name` VARCHAR(128) NOT NULL,
  `description` TEXT NOT NULL,
  `investigationUuid` VARCHAR(36) NOT NULL,
  `clueUniqueIdentifier` VARCHAR(36) NOT NULL,
  `clueType` VARCHAR(64) NOT NULL,
  `worldUniqueIdentifier` VARCHAR(36) NOT NULL,
  `clueXLocation` DOUBLE NOT NULL,
  `clueYLocation` DOUBLE NOT NULL,
  `clueZLocation` DOUBLE NOT NULL,
  `clueYaw` FLOAT NOT NULL,
  `cluePitch` FLOAT NOT NULL,
  `ownerEntityUniqueIdentifier` VARCHAR(36),
  `timeOfDeathEpochMs` BIGINT NOT NULL,
  `skinValue` TEXT,
  `skinSignature` TEXT,
  CONSTRAINT `fk_player_corpse_clues_investigation_uuid` FOREIGN KEY (`investigationUuid`) REFERENCES `Investigation` (`investigationUniqueIdentifier`) ON DELETE CASCADE ON UPDATE CASCADE,
  PRIMARY KEY (`clueUniqueIdentifier`),
  UNIQUE KEY `idx_player_corpse_clues_clue_unique_identifier` (`clueUniqueIdentifier`),
  KEY `idx_player_corpse_clues_owner_entity_unique_identifier` (`ownerEntityUniqueIdentifier`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `TameableCorpseClue` (
  `keyName` VARCHAR(128) NOT NULL,
  `namespace` VARCHAR(64) NOT NULL,
  `name` VARCHAR(128) NOT NULL,
  `description` TEXT NOT NULL,
  `investigationUuid` VARCHAR(36) NOT NULL,
  `clueUniqueIdentifier` VARCHAR(36) NOT NULL,
  `clueType` VARCHAR(64) NOT NULL,
  `worldUniqueIdentifier` VARCHAR(36) NOT NULL,
  `clueXLocation` DOUBLE NOT NULL,
  `clueYLocation` DOUBLE NOT NULL,
  `clueZLocation` DOUBLE NOT NULL,
  `clueYaw` FLOAT NOT NULL,
  `cluePitch` FLOAT NOT NULL,
  `ownerEntityUniqueIdentifier` VARCHAR(36),
  `timeOfDeathEpochMs` BIGINT NOT NULL,
  `entityUuid` VARCHAR(36) NOT NULL,
  `entityType` VARCHAR(64) NOT NULL,
  `tameableOwnerUuid` VARCHAR(36) NOT NULL,
  `petSerializedComponentName` VARCHAR(128) NOT NULL,
  `collarColor` VARCHAR(32) NOT NULL,
  CONSTRAINT `fk_tameable_corpse_clues_investigation_uuid` FOREIGN KEY (`investigationUuid`) REFERENCES `Investigation` (`investigationUniqueIdentifier`) ON DELETE CASCADE ON UPDATE CASCADE,
  PRIMARY KEY (`clueUniqueIdentifier`),
  UNIQUE KEY `idx_tameable_corpse_clues_clue_unique_identifier` (`clueUniqueIdentifier`),
  KEY `idx_tameable_corpse_clues_owner_entity_unique_identifier` (`ownerEntityUniqueIdentifier`),
  KEY `idx_tameable_corpse_clues_entity_uuid` (`entityUuid`),
  KEY `idx_tameable_corpse_clues_entity_type` (`entityType`),
  KEY `idx_tameable_corpse_clues_tameable_owner_uuid` (`tameableOwnerUuid`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `ItemClue` (
  `keyName` VARCHAR(128) NOT NULL,
  `namespace` VARCHAR(64) NOT NULL,
  `name` VARCHAR(128) NOT NULL,
  `description` TEXT NOT NULL,
  `investigationUuid` VARCHAR(36) NOT NULL,
  `clueUniqueIdentifier` VARCHAR(36) NOT NULL,
  `clueType` VARCHAR(64) NOT NULL,
  `worldUniqueIdentifier` VARCHAR(36) NOT NULL,
  `clueXLocation` DOUBLE NOT NULL,
  `clueYLocation` DOUBLE NOT NULL,
  `clueZLocation` DOUBLE NOT NULL,
  `clueYaw` FLOAT NOT NULL,
  `cluePitch` FLOAT NOT NULL,
  `ownerUuid` VARCHAR(36) NOT NULL,
  `itemBytes` BLOB NOT NULL,
  CONSTRAINT `fk_item_clues_investigation_uuid` FOREIGN KEY (`investigationUuid`) REFERENCES `Investigation` (`investigationUniqueIdentifier`) ON DELETE CASCADE ON UPDATE CASCADE,
  PRIMARY KEY (`clueUniqueIdentifier`),
  UNIQUE KEY `idx_item_clues_clue_unique_identifier` (`clueUniqueIdentifier`),
  KEY `idx_item_clues_owner_uuid` (`ownerUuid`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `InvestigationDetective` (
  `assignmentUniqueIdentifier` VARCHAR(36) NOT NULL,
  `investigationUniqueIdentifier` VARCHAR(36) NOT NULL,
  `detectiveUniqueIdentifier` VARCHAR(36) NOT NULL,
  `progress` INT NOT NULL,
  PRIMARY KEY (`assignmentUniqueIdentifier`),
  CONSTRAINT `fk_investigation_detectives_investigation_unique_identifier` FOREIGN KEY (`investigationUniqueIdentifier`) REFERENCES `Investigation` (`investigationUniqueIdentifier`) ON DELETE CASCADE ON UPDATE CASCADE,
  KEY `idx_investigation_detectives_investigation_unique_identifier` (`investigationUniqueIdentifier`),
  KEY `idx_investigation_detectives_detective_unique_identifier` (`detectiveUniqueIdentifier`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `PoliceRecord` (
  `playerUniqueIdentifier` VARCHAR(36) NOT NULL,
  `createdAtEpochMs` BIGINT NOT NULL,
  PRIMARY KEY (`playerUniqueIdentifier`),
  KEY `idx_police_records_player_unique_identifier` (`playerUniqueIdentifier`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `CriminalRecord` (
  `playerUniqueIdentifier` VARCHAR(36) NOT NULL,
  `wantedLevel` INT NOT NULL,
  `createdAtEpochMs` BIGINT NOT NULL,
  PRIMARY KEY (`playerUniqueIdentifier`),
  KEY `idx_criminal_records_player_unique_identifier` (`playerUniqueIdentifier`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `WantedLevelHistory` (
  `changeUuid` VARCHAR(36) NOT NULL,
  `criminalUniqueIdentifier` VARCHAR(36) NOT NULL,
  `changedAtEpochMs` BIGINT NOT NULL,
  `previousWantedLevel` INT NOT NULL,
  `newWantedLevel` INT NOT NULL,
  `actorIdentifier` VARCHAR(255),
  `reason` TEXT,
  `investigationUniqueIdentifier` VARCHAR(36),
  `metadata` TEXT,
  `sentenceMinutes` INT,
  `removesChangeUuid` VARCHAR(36),
  `fineCents` BIGINT,
  `judgedWindowMs` BIGINT,
  `judgedShare` DOUBLE,
  `judgedDefendOthers` BOOLEAN,
  `judgedStepInGraceMs` BIGINT,
  `victimUniqueIdentifier` VARCHAR(36),
  PRIMARY KEY (`changeUuid`),
  KEY `idx_wanted_level_history_criminal_unique_identifier` (`criminalUniqueIdentifier`),
  KEY `idx_wanted_level_history_investigation_unique_identifier` (`investigationUniqueIdentifier`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `CaptureHistory` (
  `captureUuid` VARCHAR(36) NOT NULL,
  `criminalUniqueIdentifier` VARCHAR(36) NOT NULL,
  `capturedAtEpochMs` BIGINT NOT NULL,
  `wantedLevelAtCapture` INT NOT NULL,
  `capturedByUniqueIdentifier` VARCHAR(36) NOT NULL,
  `metadata` TEXT,
  PRIMARY KEY (`captureUuid`),
  KEY `idx_capture_history_criminal_unique_identifier` (`criminalUniqueIdentifier`),
  KEY `idx_capture_history_captured_by_unique_identifier` (`capturedByUniqueIdentifier`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `JailHistory` (
  `changeUuid` VARCHAR(36) NOT NULL,
  `criminalUniqueIdentifier` VARCHAR(36) NOT NULL,
  `eventType` VARCHAR(16) NOT NULL,
  `eventAtEpochMs` BIGINT NOT NULL,
  `actorIdentifier` VARCHAR(255),
  `reason` TEXT,
  `jailRegionIdentifier` VARCHAR(255),
  `sentenceLengthMs` BIGINT,
  `releaseReason` VARCHAR(64),
  `metadata` TEXT,
  `remainingMs` BIGINT,
  `checkpointAtEpochMs` BIGINT,
  `serving` BOOLEAN,
  PRIMARY KEY (`changeUuid`),
  KEY `idx_jail_history_criminal_unique_identifier` (`criminalUniqueIdentifier`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `JailInventory` (
  `jailChangeUuid` VARCHAR(36) NOT NULL,
  `playerUniqueIdentifier` VARCHAR(36) NOT NULL,
  `status` VARCHAR(24) NOT NULL,
  `storageBytes` MEDIUMBLOB,
  `armorBytes` MEDIUMBLOB,
  `offHandBytes` MEDIUMBLOB,
  `confiscatedAtEpochMs` BIGINT,
  `releasedAtEpochMs` BIGINT,
  PRIMARY KEY (`playerUniqueIdentifier`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `FugitiveStatus` (
  `playerUniqueIdentifier` VARCHAR(36) NOT NULL,
  `timeAsFugitive` BIGINT NOT NULL,
  `isFugitive` BOOLEAN NOT NULL,
  PRIMARY KEY (`playerUniqueIdentifier`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `FineDebt` (
  `debtUuid` VARCHAR(36) NOT NULL,
  `debtorUniqueIdentifier` VARCHAR(36) NOT NULL,
  `government` VARCHAR(64) NOT NULL,
  `jailChangeUuid` VARCHAR(36),
  `reason` TEXT,
  `amountCents` BIGINT NOT NULL,
  `paidCents` BIGINT NOT NULL,
  `refundedCents` BIGINT NOT NULL,
  `leviedAtEpochMs` BIGINT NOT NULL,
  `settled` BOOLEAN NOT NULL,
  `settledAtEpochMs` BIGINT,
  `attemptNumber` INT NOT NULL,
  `pendingAttemptCents` BIGINT,
  PRIMARY KEY (`debtUuid`),
  KEY `idx_fine_debts_debtor_unique_identifier` (`debtorUniqueIdentifier`),
  KEY `idx_fine_debts_jail_change_uuid` (`jailChangeUuid`),
  KEY `idx_fine_debts_settled` (`settled`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `PlayerSettings` (
  `playerUniqueIdentifier` VARCHAR(36) NOT NULL,
  `performanceMode` BOOLEAN NOT NULL,
  `consentToKills` BOOLEAN NOT NULL,
  PRIMARY KEY (`playerUniqueIdentifier`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `PlayerKillPair` (
  `pairUuid` VARCHAR(36) NOT NULL,
  `killerUniqueIdentifier` VARCHAR(36) NOT NULL,
  `victimUniqueIdentifier` VARCHAR(36) NOT NULL,
  `killCount` INT NOT NULL,
  `lastDecayAtEpochMs` BIGINT NOT NULL,
  PRIMARY KEY (`pairUuid`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `PlayerKillTotal` (
  `killerUniqueIdentifier` VARCHAR(36) NOT NULL,
  `killCount` INT NOT NULL,
  `lastDecayAtEpochMs` BIGINT NOT NULL,
  PRIMARY KEY (`killerUniqueIdentifier`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `ReplaySession` (
  `viewerUniqueIdentifier` VARCHAR(36) NOT NULL,
  `investigationUniqueIdentifier` VARCHAR(36) NOT NULL,
  `worldUniqueIdentifier` VARCHAR(36) NOT NULL,
  `x` DOUBLE NOT NULL,
  `y` DOUBLE NOT NULL,
  `z` DOUBLE NOT NULL,
  `yaw` DOUBLE NOT NULL,
  `pitch` DOUBLE NOT NULL,
  `originalGamemode` VARCHAR(16) NOT NULL,
  `startedAtEpochMs` BIGINT NOT NULL,
  PRIMARY KEY (`viewerUniqueIdentifier`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
