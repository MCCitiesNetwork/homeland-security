-- The tables as they were before V10 renamed them, for SchemaRenameIT: the shipped tables.sql at
-- version 9, with the table V3 made. Never shipped and never edited; MigrationsTest pins its checksum.
-- It is the shipped DDL, not a dump of production, so it shows a database the code made, not one
-- edited by hand.
--
-- Every table the plugin uses, created at boot after the migrations have run.
--
-- CREATE TABLE IF NOT EXISTS does nothing to a table that already exists, so changing a table here
-- reaches new servers only. A change to an existing table also needs a migration under sql/migrations/
-- and a MigrationStep in HomelandSecuritySchemaMigrator.STEPS. SchemaSnapshotTest holds these
-- statements to src/test/resources/schema/expected-schema.sql, so a change shows up in review.
--
-- Parents come before their children: MySQL refuses a foreign key to a table that does not exist
-- yet. Statements end with a semicolon at the end of a line; SchemaScript splits on that.

CREATE TABLE IF NOT EXISTS `investigations` (
  `title_plain_text` VARCHAR(256) NOT NULL,
  `status` VARCHAR(36) NOT NULL,
  `created_at_epoch_ms` BIGINT NOT NULL,
  `investigation_type` VARCHAR(36),
  `investigation_unique_identifier` VARCHAR(36),
  KEY `idx_investigations_investigation_type` (`investigation_type`),
  PRIMARY KEY (`investigation_unique_identifier`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `record_voids` (
  `void_uuid` VARCHAR(36) NOT NULL,
  `void_kind` VARCHAR(16) NOT NULL,
  `investigation_unique_identifier` VARCHAR(36),
  `voided_at_epoch_ms` BIGINT NOT NULL,
  `voided_by_unique_identifier` VARCHAR(36) NOT NULL,
  `reason` TEXT NOT NULL,
  `records_erased` BOOLEAN NOT NULL,
  `jailings_erased` INT NOT NULL,
  `players_released` INT NOT NULL,
  `fine_cents_cancelled` BIGINT NOT NULL,
  `reviewed_at_epoch_ms` BIGINT,
  `reviewed_by_unique_identifier` VARCHAR(36),
  PRIMARY KEY (`void_uuid`),
  KEY `idx_record_voids_investigation_unique_identifier` (`investigation_unique_identifier`),
  CONSTRAINT `fk_record_voids_investigation_unique_identifier` FOREIGN KEY (`investigation_unique_identifier`) REFERENCES `investigations` (`investigation_unique_identifier`) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `record_void_charges` (
  `change_uuid` VARCHAR(36) NOT NULL,
  `void_uuid` VARCHAR(36) NOT NULL,
  `criminal_unique_identifier` VARCHAR(36) NOT NULL,
  `investigation_unique_identifier` VARCHAR(36),
  `changed_at_epoch_ms` BIGINT NOT NULL,
  `wanted_points` INT NOT NULL,
  `sentence_minutes` INT,
  `fine_cents` BIGINT,
  `reason` TEXT,
  `judged_window_ms` BIGINT,
  `judged_share` DOUBLE,
  `judged_defend_others` BOOLEAN,
  `victim_unique_identifier` VARCHAR(36),
  PRIMARY KEY (`change_uuid`),
  KEY `idx_record_void_charges_void_uuid` (`void_uuid`),
  CONSTRAINT `fk_record_void_charges_void_uuid` FOREIGN KEY (`void_uuid`) REFERENCES `record_voids` (`void_uuid`) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `investigation_scanner_locations` (
  `unique_identifier` VARCHAR(36),
  `x_coordinate` INT,
  `y_coordinate` INT,
  `z_coordinate` INT,
  `world_unique_identifier` VARCHAR(36),
  PRIMARY KEY (`unique_identifier`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `investigation_progress_sessions` (
  `session_id` VARCHAR(36) NOT NULL,
  `investigation_id` VARCHAR(36) NOT NULL,
  `detective_id` VARCHAR(36) NOT NULL,
  `points` INT NOT NULL,
  `clues_found` INT NOT NULL,
  `status` VARCHAR(32) NOT NULL,
  `started_at_epoch_ms` BIGINT NOT NULL,
  `updated_at_epoch_ms` BIGINT NOT NULL,
  `ended_at_epoch_ms` BIGINT,
  PRIMARY KEY (`session_id`),
  KEY `idx_investigation_progress_sessions_investigation_id` (`investigation_id`),
  KEY `idx_investigation_progress_sessions_detective_id` (`detective_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `investigation_session_clues` (
  `entry_id` VARCHAR(36) NOT NULL,
  `session_id` VARCHAR(36) NOT NULL,
  `clue_id` VARCHAR(36) NOT NULL,
  `discovery_type` VARCHAR(16) NOT NULL,
  `discovered_at_epoch_ms` BIGINT NOT NULL,
  PRIMARY KEY (`entry_id`),
  KEY `idx_investigation_session_clues_session_id` (`session_id`),
  KEY `idx_investigation_session_clues_clue_id` (`clue_id`),
  KEY `idx_investigation_session_clues_discovery_type` (`discovery_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `investigation_session_awards` (
  `award_id` VARCHAR(36) NOT NULL,
  `session_id` VARCHAR(36) NOT NULL,
  `amount` INT NOT NULL,
  `reason` VARCHAR(255),
  `awarded_at_epoch_ms` BIGINT NOT NULL,
  PRIMARY KEY (`award_id`),
  KEY `idx_investigation_session_awards_session_id` (`session_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `fights` (
  `investigation_uuid` VARCHAR(36) NOT NULL,
  `fight_unique_identifier` VARCHAR(36) NOT NULL,
  `fight_start_epoch_ms` BIGINT NOT NULL,
  `fight_end_epoch_ms` BIGINT NOT NULL,
  CONSTRAINT `fk_fights_investigation_uuid` FOREIGN KEY (`investigation_uuid`) REFERENCES `investigations` (`investigation_unique_identifier`) ON DELETE CASCADE ON UPDATE CASCADE,
  KEY `idx_fights_investigation_uuid` (`investigation_uuid`),
  PRIMARY KEY (`fight_unique_identifier`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `attacks` (
  `unique_identifier` VARCHAR(36) NOT NULL,
  `investigation_uuid` VARCHAR(36) NOT NULL,
  `damage_type` VARCHAR(64) NOT NULL,
  `timestamp_epoch_ms` BIGINT NOT NULL,
  `victim_uuid` VARCHAR(36) NOT NULL,
  `world` VARCHAR(64) NOT NULL,
  `attack_x_location` DOUBLE NOT NULL,
  `attack_y_location` DOUBLE NOT NULL,
  `attack_z_location` DOUBLE NOT NULL,
  `was_hit` BOOLEAN NOT NULL,
  `damage` DOUBLE NOT NULL,
  `was_lethal` BOOLEAN NOT NULL,
  `attacker_uuid` VARCHAR(36),
  `damager_entity_type` VARCHAR(64),
  `weapon_bytes` BLOB,
  `projectile_bytes` BLOB,
  `distance` DOUBLE,
  `yaw` DOUBLE,
  `pitch` DOUBLE,
  `dealt_order` INT,
  `answering_attacker_uuid` VARCHAR(36),
  `answering_victim_uuid` VARCHAR(36),
  `lawful` BOOLEAN,
  PRIMARY KEY (`unique_identifier`),
  CONSTRAINT `fk_attacks_investigation_uuid` FOREIGN KEY (`investigation_uuid`) REFERENCES `investigations` (`investigation_unique_identifier`) ON DELETE CASCADE ON UPDATE CASCADE,
  KEY `idx_attacks_investigation_uuid` (`investigation_uuid`),
  KEY `idx_attacks_damage_type` (`damage_type`),
  KEY `idx_attacks_victim_uuid` (`victim_uuid`),
  KEY `idx_attacks_attacker_uuid` (`attacker_uuid`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `step_in_notices` (
  `investigation_uuid` VARCHAR(36) NOT NULL,
  `attacker_uuid` VARCHAR(36) NOT NULL,
  `victim_uuid` VARCHAR(36) NOT NULL,
  `bystander_uuid` VARCHAR(36) NOT NULL,
  `told_at_epoch_ms` BIGINT NOT NULL,
  PRIMARY KEY (`investigation_uuid`, `attacker_uuid`, `victim_uuid`, `bystander_uuid`),
  CONSTRAINT `fk_step_in_notices_investigation_uuid` FOREIGN KEY (`investigation_uuid`) REFERENCES `investigations` (`investigation_unique_identifier`) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `murder-investigations` (
  `investigation_unique_identifier` VARCHAR(36),
  `is_self_defence` BOOLEAN NOT NULL,
  `corpse_clue_investigation_uuid` VARCHAR(36),
  `death_cause` VARCHAR(128) NOT NULL,
  PRIMARY KEY (`investigation_unique_identifier`),
  CONSTRAINT `fk_murder-investigations_investigation_unique_identifier` FOREIGN KEY (`investigation_unique_identifier`) REFERENCES `investigations` (`investigation_unique_identifier`) ON DELETE CASCADE ON UPDATE CASCADE,
  KEY `idx_murder-investigations_investigation_unique_identifier` (`investigation_unique_identifier`),
  KEY `idx_murder-investigations_corpse_clue_investigation_uuid` (`corpse_clue_investigation_uuid`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `player_corpse_clues` (
  `key_name` VARCHAR(128) NOT NULL,
  `namespace` VARCHAR(64) NOT NULL,
  `name` VARCHAR(128) NOT NULL,
  `description` TEXT NOT NULL,
  `investigation_uuid` VARCHAR(36) NOT NULL,
  `clue_unique_identifier` VARCHAR(36) NOT NULL,
  `clue_type` VARCHAR(64) NOT NULL,
  `world_unique_identifier` VARCHAR(36) NOT NULL,
  `clue_x_location` DOUBLE NOT NULL,
  `clue_y_location` DOUBLE NOT NULL,
  `clue_z_location` DOUBLE NOT NULL,
  `clue_yaw` FLOAT NOT NULL,
  `clue_pitch` FLOAT NOT NULL,
  `owner_entity_unique_identifier` VARCHAR(36),
  `time_of_death_epoch_ms` BIGINT NOT NULL,
  `skin_value` TEXT,
  `skin_signature` TEXT,
  CONSTRAINT `fk_player_corpse_clues_investigation_uuid` FOREIGN KEY (`investigation_uuid`) REFERENCES `investigations` (`investigation_unique_identifier`) ON DELETE CASCADE ON UPDATE CASCADE,
  PRIMARY KEY (`clue_unique_identifier`),
  UNIQUE KEY `idx_player_corpse_clues_clue_unique_identifier` (`clue_unique_identifier`),
  KEY `idx_player_corpse_clues_owner_entity_unique_identifier` (`owner_entity_unique_identifier`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `tameable_corpse_clues` (
  `key_name` VARCHAR(128) NOT NULL,
  `namespace` VARCHAR(64) NOT NULL,
  `name` VARCHAR(128) NOT NULL,
  `description` TEXT NOT NULL,
  `investigation_uuid` VARCHAR(36) NOT NULL,
  `clue_unique_identifier` VARCHAR(36) NOT NULL,
  `clue_type` VARCHAR(64) NOT NULL,
  `world_unique_identifier` VARCHAR(36) NOT NULL,
  `clue_x_location` DOUBLE NOT NULL,
  `clue_y_location` DOUBLE NOT NULL,
  `clue_z_location` DOUBLE NOT NULL,
  `clue_yaw` FLOAT NOT NULL,
  `clue_pitch` FLOAT NOT NULL,
  `owner_entity_unique_identifier` VARCHAR(36),
  `time_of_death_epoch_ms` BIGINT NOT NULL,
  `entity_uuid` VARCHAR(36) NOT NULL,
  `entity_type` VARCHAR(64) NOT NULL,
  `tameable_owner_uuid` VARCHAR(36) NOT NULL,
  `pet_serialized_component_name` VARCHAR(128) NOT NULL,
  `collar_color` VARCHAR(32) NOT NULL,
  CONSTRAINT `fk_tameable_corpse_clues_investigation_uuid` FOREIGN KEY (`investigation_uuid`) REFERENCES `investigations` (`investigation_unique_identifier`) ON DELETE CASCADE ON UPDATE CASCADE,
  PRIMARY KEY (`clue_unique_identifier`),
  UNIQUE KEY `idx_tameable_corpse_clues_clue_unique_identifier` (`clue_unique_identifier`),
  KEY `idx_tameable_corpse_clues_owner_entity_unique_identifier` (`owner_entity_unique_identifier`),
  KEY `idx_tameable_corpse_clues_entity_uuid` (`entity_uuid`),
  KEY `idx_tameable_corpse_clues_entity_type` (`entity_type`),
  KEY `idx_tameable_corpse_clues_tameable_owner_uuid` (`tameable_owner_uuid`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `item_clues` (
  `key_name` VARCHAR(128) NOT NULL,
  `namespace` VARCHAR(64) NOT NULL,
  `name` VARCHAR(128) NOT NULL,
  `description` TEXT NOT NULL,
  `investigation_uuid` VARCHAR(36) NOT NULL,
  `clue_unique_identifier` VARCHAR(36) NOT NULL,
  `clue_type` VARCHAR(64) NOT NULL,
  `world_unique_identifier` VARCHAR(36) NOT NULL,
  `clue_x_location` DOUBLE NOT NULL,
  `clue_y_location` DOUBLE NOT NULL,
  `clue_z_location` DOUBLE NOT NULL,
  `clue_yaw` FLOAT NOT NULL,
  `clue_pitch` FLOAT NOT NULL,
  `owner_uuid` VARCHAR(36) NOT NULL,
  `item_bytes` BLOB NOT NULL,
  CONSTRAINT `fk_item_clues_investigation_uuid` FOREIGN KEY (`investigation_uuid`) REFERENCES `investigations` (`investigation_unique_identifier`) ON DELETE CASCADE ON UPDATE CASCADE,
  PRIMARY KEY (`clue_unique_identifier`),
  UNIQUE KEY `idx_item_clues_clue_unique_identifier` (`clue_unique_identifier`),
  KEY `idx_item_clues_owner_uuid` (`owner_uuid`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `investigation_detectives` (
  `assignment_unique_identifier` VARCHAR(36) NOT NULL,
  `investigation_unique_identifier` VARCHAR(36) NOT NULL,
  `detective_unique_identifier` VARCHAR(36) NOT NULL,
  `progress` INT NOT NULL,
  PRIMARY KEY (`assignment_unique_identifier`),
  CONSTRAINT `fk_investigation_detectives_investigation_unique_identifier` FOREIGN KEY (`investigation_unique_identifier`) REFERENCES `investigations` (`investigation_unique_identifier`) ON DELETE CASCADE ON UPDATE CASCADE,
  KEY `idx_investigation_detectives_investigation_unique_identifier` (`investigation_unique_identifier`),
  KEY `idx_investigation_detectives_detective_unique_identifier` (`detective_unique_identifier`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `police_records` (
  `player_unique_identifier` VARCHAR(36) NOT NULL,
  `created_at_epoch_ms` BIGINT NOT NULL,
  PRIMARY KEY (`player_unique_identifier`),
  KEY `idx_police_records_player_unique_identifier` (`player_unique_identifier`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `criminal_records` (
  `player_unique_identifier` VARCHAR(36) NOT NULL,
  `wanted_level` INT NOT NULL,
  `created_at_epoch_ms` BIGINT NOT NULL,
  PRIMARY KEY (`player_unique_identifier`),
  KEY `idx_criminal_records_player_unique_identifier` (`player_unique_identifier`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `wanted_level_history` (
  `change_uuid` VARCHAR(36) NOT NULL,
  `criminal_unique_identifier` VARCHAR(36) NOT NULL,
  `changed_at_epoch_ms` BIGINT NOT NULL,
  `previous_wanted_level` INT NOT NULL,
  `new_wanted_level` INT NOT NULL,
  `actor_identifier` VARCHAR(255),
  `reason` TEXT,
  `investigation_unique_identifier` VARCHAR(36),
  `metadata` TEXT,
  `sentence_minutes` INT,
  `removes_change_uuid` VARCHAR(36),
  `fine_cents` BIGINT,
  `judged_window_ms` BIGINT,
  `judged_share` DOUBLE,
  `judged_defend_others` BOOLEAN,
  `victim_unique_identifier` VARCHAR(36),
  PRIMARY KEY (`change_uuid`),
  KEY `idx_wanted_level_history_criminal_unique_identifier` (`criminal_unique_identifier`),
  KEY `idx_wanted_level_history_investigation_unique_identifier` (`investigation_unique_identifier`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `capture_history` (
  `capture_uuid` VARCHAR(36) NOT NULL,
  `criminal_unique_identifier` VARCHAR(36) NOT NULL,
  `captured_at_epoch_ms` BIGINT NOT NULL,
  `wanted_level_at_capture` INT NOT NULL,
  `captured_by_unique_identifier` VARCHAR(36) NOT NULL,
  `metadata` TEXT,
  PRIMARY KEY (`capture_uuid`),
  KEY `idx_capture_history_criminal_unique_identifier` (`criminal_unique_identifier`),
  KEY `idx_capture_history_captured_by_unique_identifier` (`captured_by_unique_identifier`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `jail_history` (
  `change_uuid` VARCHAR(36) NOT NULL,
  `criminal_unique_identifier` VARCHAR(36) NOT NULL,
  `event_type` VARCHAR(16) NOT NULL,
  `event_at_epoch_ms` BIGINT NOT NULL,
  `actor_identifier` VARCHAR(255),
  `reason` TEXT,
  `jail_region_identifier` VARCHAR(255),
  `sentence_length_ms` BIGINT,
  `release_reason` VARCHAR(64),
  `metadata` TEXT,
  `remaining_ms` BIGINT,
  `checkpoint_at_epoch_ms` BIGINT,
  `serving` BOOLEAN,
  PRIMARY KEY (`change_uuid`),
  KEY `idx_jail_history_criminal_unique_identifier` (`criminal_unique_identifier`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `jail_inventory` (
  `jail_change_uuid` VARCHAR(36) NOT NULL,
  `player_unique_identifier` VARCHAR(36) NOT NULL,
  `status` VARCHAR(24) NOT NULL,
  `storage_bytes` MEDIUMBLOB,
  `armor_bytes` MEDIUMBLOB,
  `off_hand_bytes` MEDIUMBLOB,
  `confiscated_at_epoch_ms` BIGINT,
  `released_at_epoch_ms` BIGINT,
  PRIMARY KEY (`player_unique_identifier`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `fugitive_status` (
  `player_unique_identifier` VARCHAR(36) NOT NULL,
  `time_as_fugitive` BIGINT NOT NULL,
  `is_fugitive` BOOLEAN NOT NULL,
  PRIMARY KEY (`player_unique_identifier`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `fine_debts` (
  `debt_uuid` VARCHAR(36) NOT NULL,
  `debtor_unique_identifier` VARCHAR(36) NOT NULL,
  `government` VARCHAR(64) NOT NULL,
  `jail_change_uuid` VARCHAR(36),
  `reason` TEXT,
  `amount_cents` BIGINT NOT NULL,
  `paid_cents` BIGINT NOT NULL,
  `refunded_cents` BIGINT NOT NULL,
  `levied_at_epoch_ms` BIGINT NOT NULL,
  `settled` BOOLEAN NOT NULL,
  `settled_at_epoch_ms` BIGINT,
  `attempt_number` INT NOT NULL,
  `pending_attempt_cents` BIGINT,
  PRIMARY KEY (`debt_uuid`),
  KEY `idx_fine_debts_debtor_unique_identifier` (`debtor_unique_identifier`),
  KEY `idx_fine_debts_jail_change_uuid` (`jail_change_uuid`),
  KEY `idx_fine_debts_settled` (`settled`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `player_settings` (
  `player_unique_identifier` VARCHAR(36) NOT NULL,
  `performance_mode` BOOLEAN NOT NULL,
  `consent_to_kills` BOOLEAN NOT NULL,
  PRIMARY KEY (`player_unique_identifier`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `player_kill_pairs` (
  `pair_uuid` VARCHAR(36) NOT NULL,
  `killer_unique_identifier` VARCHAR(36) NOT NULL,
  `victim_unique_identifier` VARCHAR(36) NOT NULL,
  `kill_count` INT NOT NULL,
  `last_decay_at_epoch_ms` BIGINT NOT NULL,
  PRIMARY KEY (`pair_uuid`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `player_kill_totals` (
  `killer_unique_identifier` VARCHAR(36) NOT NULL,
  `kill_count` INT NOT NULL,
  `last_decay_at_epoch_ms` BIGINT NOT NULL,
  PRIMARY KEY (`killer_unique_identifier`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS `replay_sessions` (
  `viewer_unique_identifier` VARCHAR(36) NOT NULL,
  `investigation_unique_identifier` VARCHAR(36) NOT NULL,
  `world_unique_identifier` VARCHAR(36) NOT NULL,
  `x` DOUBLE NOT NULL,
  `y` DOUBLE NOT NULL,
  `z` DOUBLE NOT NULL,
  `yaw` DOUBLE NOT NULL,
  `pitch` DOUBLE NOT NULL,
  `original_gamemode` VARCHAR(16) NOT NULL,
  `started_at_epoch_ms` BIGINT NOT NULL,
  PRIMARY KEY (`viewer_unique_identifier`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Made by V3, not by table creation, so a database at version 9 has it too.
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
