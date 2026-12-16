-- The tables of the production database at schema version 9, as `mariadb-dump --no-data` wrote them
-- on 2026-11-26: definitions only, no rows. Only the CREATE TABLE statements are kept, parents first
-- (investigations, then record_voids) so a foreign key finds its table. Includes the old
-- schema_version table and jail_inventory_orphaned, which V3 made.
--
-- A fixture for SchemaRenameIT: never edited, and MigrationsTest pins its checksum. It is the second
-- starting point beside tables-before-v10.sql. That file is the shipped DDL at version 9, what the
-- code makes; this one is what production really holds, after years of migrations and hand edits.
-- V10 is proved against both. The differences between the two are listed in KNOWN-SCHEMA-ISSUES.md.
--
-- Statements end with a semicolon at the end of a line; SqlScripts splits on that.

CREATE TABLE `investigations` (
  `title_plain_text` varchar(256) NOT NULL,
  `status` varchar(36) NOT NULL,
  `created_at_epoch_ms` bigint(20) NOT NULL,
  `investigation_type` varchar(36) DEFAULT NULL,
  `investigation_unique_identifier` varchar(36) NOT NULL,
  PRIMARY KEY (`investigation_unique_identifier`),
  KEY `idx_investigations_investigation_type` (`investigation_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `record_voids` (
  `void_uuid` varchar(36) NOT NULL,
  `void_kind` varchar(16) NOT NULL,
  `investigation_unique_identifier` varchar(36) DEFAULT NULL,
  `voided_at_epoch_ms` bigint(20) NOT NULL,
  `voided_by_unique_identifier` varchar(36) NOT NULL,
  `reason` text NOT NULL,
  `records_erased` tinyint(1) NOT NULL,
  `jailings_erased` int(11) NOT NULL,
  `players_released` int(11) NOT NULL,
  `fine_cents_cancelled` bigint(20) NOT NULL,
  `reviewed_at_epoch_ms` bigint(20) DEFAULT NULL,
  `reviewed_by_unique_identifier` varchar(36) DEFAULT NULL,
  PRIMARY KEY (`void_uuid`),
  KEY `idx_record_voids_investigation_unique_identifier` (`investigation_unique_identifier`),
  CONSTRAINT `fk_record_voids_investigation_unique_identifier` FOREIGN KEY (`investigation_unique_identifier`) REFERENCES `investigations` (`investigation_unique_identifier`) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `attacks` (
  `unique_identifier` varchar(36) NOT NULL,
  `investigation_uuid` varchar(36) NOT NULL,
  `damage_type` varchar(64) NOT NULL,
  `timestamp_epoch_ms` bigint(20) NOT NULL,
  `victim_uuid` varchar(36) NOT NULL,
  `world` varchar(64) NOT NULL,
  `attack_x_location` double NOT NULL,
  `attack_y_location` double NOT NULL,
  `attack_z_location` double NOT NULL,
  `was_hit` tinyint(1) NOT NULL,
  `damage` double NOT NULL,
  `was_lethal` tinyint(1) NOT NULL,
  `attacker_uuid` varchar(36) DEFAULT NULL,
  `damager_entity_type` varchar(64) DEFAULT NULL,
  `weapon_bytes` blob DEFAULT NULL,
  `projectile_bytes` blob DEFAULT NULL,
  `distance` double DEFAULT NULL,
  `yaw` double DEFAULT NULL,
  `pitch` double DEFAULT NULL,
  `dealt_order` int(11) DEFAULT NULL,
  `answering_attacker_uuid` varchar(36) DEFAULT NULL,
  `answering_victim_uuid` varchar(36) DEFAULT NULL,
  `lawful` tinyint(1) DEFAULT NULL,
  PRIMARY KEY (`unique_identifier`),
  KEY `idx_attacks_investigation_uuid` (`investigation_uuid`),
  KEY `idx_attacks_damage_type` (`damage_type`),
  KEY `idx_attacks_victim_uuid` (`victim_uuid`),
  KEY `idx_attacks_attacker_uuid` (`attacker_uuid`),
  CONSTRAINT `fk_attacks_investigation_uuid` FOREIGN KEY (`investigation_uuid`) REFERENCES `investigations` (`investigation_unique_identifier`) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `capture_history` (
  `capture_uuid` varchar(36) NOT NULL,
  `criminal_unique_identifier` varchar(36) NOT NULL,
  `captured_at_epoch_ms` bigint(20) NOT NULL,
  `wanted_level_at_capture` int(11) NOT NULL,
  `captured_by_unique_identifier` varchar(36) NOT NULL,
  `metadata` text DEFAULT NULL,
  PRIMARY KEY (`capture_uuid`),
  KEY `idx_capture_history_criminal_unique_identifier` (`criminal_unique_identifier`),
  KEY `idx_capture_history_captured_by_unique_identifier` (`captured_by_unique_identifier`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `criminal_records` (
  `player_unique_identifier` varchar(36) NOT NULL,
  `wanted_level` int(11) NOT NULL,
  `created_at_epoch_ms` bigint(20) NOT NULL,
  PRIMARY KEY (`player_unique_identifier`),
  KEY `idx_criminal_records_player_unique_identifier` (`player_unique_identifier`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `fights` (
  `investigation_uuid` varchar(36) NOT NULL,
  `fight_unique_identifier` varchar(36) NOT NULL,
  `fight_start_epoch_ms` bigint(20) NOT NULL,
  `fight_end_epoch_ms` bigint(20) NOT NULL,
  PRIMARY KEY (`fight_unique_identifier`),
  KEY `idx_fights_investigation_uuid` (`investigation_uuid`),
  CONSTRAINT `fk_fights_investigation_uuid` FOREIGN KEY (`investigation_uuid`) REFERENCES `investigations` (`investigation_unique_identifier`) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `fine_debts` (
  `debt_uuid` varchar(36) NOT NULL,
  `debtor_unique_identifier` varchar(36) NOT NULL,
  `government` varchar(64) NOT NULL,
  `jail_change_uuid` varchar(36) DEFAULT NULL,
  `reason` text DEFAULT NULL,
  `amount_cents` bigint(20) NOT NULL,
  `paid_cents` bigint(20) NOT NULL,
  `refunded_cents` bigint(20) NOT NULL,
  `levied_at_epoch_ms` bigint(20) NOT NULL,
  `settled` tinyint(1) NOT NULL,
  `settled_at_epoch_ms` bigint(20) DEFAULT NULL,
  `attempt_number` int(11) NOT NULL,
  `pending_attempt_cents` bigint(20) DEFAULT NULL,
  PRIMARY KEY (`debt_uuid`),
  KEY `idx_fine_debts_debtor_unique_identifier` (`debtor_unique_identifier`),
  KEY `idx_fine_debts_jail_change_uuid` (`jail_change_uuid`),
  KEY `idx_fine_debts_settled` (`settled`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `fugitive_status` (
  `player_unique_identifier` varchar(36) NOT NULL,
  `time_as_fugitive` bigint(20) NOT NULL,
  `is_fugitive` tinyint(1) NOT NULL,
  PRIMARY KEY (`player_unique_identifier`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `investigation_detectives` (
  `assignment_unique_identifier` varchar(36) NOT NULL,
  `investigation_unique_identifier` varchar(36) NOT NULL,
  `detective_unique_identifier` varchar(36) NOT NULL,
  `progress` int(11) NOT NULL,
  PRIMARY KEY (`assignment_unique_identifier`),
  KEY `idx_investigation_detectives_investigation_unique_identifier` (`investigation_unique_identifier`),
  KEY `idx_investigation_detectives_detective_unique_identifier` (`detective_unique_identifier`),
  CONSTRAINT `fk_investigation_detectives_investigation_unique_identifier` FOREIGN KEY (`investigation_unique_identifier`) REFERENCES `investigations` (`investigation_unique_identifier`) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `investigation_progress_sessions` (
  `session_id` varchar(36) NOT NULL,
  `investigation_id` varchar(36) NOT NULL,
  `detective_id` varchar(36) NOT NULL,
  `points` int(11) NOT NULL,
  `clues_found` int(11) NOT NULL,
  `status` varchar(32) NOT NULL,
  `started_at_epoch_ms` bigint(20) NOT NULL,
  `updated_at_epoch_ms` bigint(20) NOT NULL,
  `ended_at_epoch_ms` bigint(20) DEFAULT NULL,
  PRIMARY KEY (`session_id`),
  KEY `idx_investigation_progress_sessions_investigation_id` (`investigation_id`),
  KEY `idx_investigation_progress_sessions_detective_id` (`detective_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `investigation_scanner_locations` (
  `unique_identifier` varchar(36) NOT NULL,
  `x_coordinate` int(11) DEFAULT NULL,
  `y_coordinate` int(11) DEFAULT NULL,
  `z_coordinate` int(11) DEFAULT NULL,
  `world_unique_identifier` varchar(36) DEFAULT NULL,
  PRIMARY KEY (`unique_identifier`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `investigation_session_awards` (
  `award_id` varchar(36) NOT NULL,
  `session_id` varchar(36) NOT NULL,
  `amount` int(11) NOT NULL,
  `reason` varchar(255) DEFAULT NULL,
  `awarded_at_epoch_ms` bigint(20) NOT NULL,
  PRIMARY KEY (`award_id`),
  KEY `idx_investigation_session_awards_session_id` (`session_id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `investigation_session_clues` (
  `entry_id` varchar(36) NOT NULL,
  `session_id` varchar(36) NOT NULL,
  `clue_id` varchar(36) NOT NULL,
  `discovery_type` varchar(16) NOT NULL,
  `discovered_at_epoch_ms` bigint(20) NOT NULL,
  PRIMARY KEY (`entry_id`),
  KEY `idx_investigation_session_clues_session_id` (`session_id`),
  KEY `idx_investigation_session_clues_clue_id` (`clue_id`),
  KEY `idx_investigation_session_clues_discovery_type` (`discovery_type`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `item_clues` (
  `key_name` varchar(128) NOT NULL,
  `namespace` varchar(64) NOT NULL,
  `name` varchar(128) NOT NULL,
  `description` text NOT NULL,
  `investigation_uuid` varchar(36) NOT NULL,
  `clue_unique_identifier` varchar(36) NOT NULL,
  `clue_type` varchar(64) NOT NULL,
  `world_unique_identifier` varchar(36) NOT NULL,
  `clue_x_location` double NOT NULL,
  `clue_y_location` double NOT NULL,
  `clue_z_location` double NOT NULL,
  `clue_yaw` float NOT NULL,
  `clue_pitch` float NOT NULL,
  `owner_uuid` varchar(36) NOT NULL,
  `item_bytes` blob NOT NULL,
  PRIMARY KEY (`clue_unique_identifier`),
  UNIQUE KEY `idx_item_clues_clue_unique_identifier` (`clue_unique_identifier`),
  KEY `fk_item_clues_investigation_uuid` (`investigation_uuid`),
  KEY `idx_item_clues_owner_uuid` (`owner_uuid`),
  CONSTRAINT `fk_item_clues_investigation_uuid` FOREIGN KEY (`investigation_uuid`) REFERENCES `investigations` (`investigation_unique_identifier`) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `jail_history` (
  `change_uuid` varchar(36) NOT NULL,
  `criminal_unique_identifier` varchar(36) NOT NULL,
  `event_type` varchar(16) NOT NULL,
  `event_at_epoch_ms` bigint(20) NOT NULL,
  `actor_identifier` varchar(255) DEFAULT NULL,
  `reason` text DEFAULT NULL,
  `jail_region_identifier` varchar(255) DEFAULT NULL,
  `sentence_length_ms` bigint(20) DEFAULT NULL,
  `release_reason` varchar(64) DEFAULT NULL,
  `metadata` text DEFAULT NULL,
  `remaining_ms` bigint(20) DEFAULT NULL,
  `checkpoint_at_epoch_ms` bigint(20) DEFAULT NULL,
  `serving` tinyint(1) DEFAULT NULL,
  PRIMARY KEY (`change_uuid`),
  KEY `idx_jail_history_criminal_unique_identifier` (`criminal_unique_identifier`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `jail_inventory` (
  `jail_change_uuid` varchar(36) NOT NULL,
  `player_unique_identifier` varchar(36) NOT NULL,
  `status` varchar(24) NOT NULL,
  `storage_bytes` mediumblob DEFAULT NULL,
  `armor_bytes` mediumblob DEFAULT NULL,
  `off_hand_bytes` mediumblob DEFAULT NULL,
  `confiscated_at_epoch_ms` bigint(20) DEFAULT NULL,
  `released_at_epoch_ms` bigint(20) DEFAULT NULL,
  PRIMARY KEY (`player_unique_identifier`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `jail_inventory_orphaned` (
  `jail_change_uuid` varchar(36) NOT NULL,
  `player_unique_identifier` varchar(36) NOT NULL,
  `status` varchar(24) NOT NULL,
  `storage_bytes` mediumblob DEFAULT NULL,
  `armor_bytes` mediumblob DEFAULT NULL,
  `off_hand_bytes` mediumblob DEFAULT NULL,
  `confiscated_at_epoch_ms` bigint(20) DEFAULT NULL,
  `released_at_epoch_ms` bigint(20) DEFAULT NULL,
  PRIMARY KEY (`jail_change_uuid`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `murder-investigations` (
  `investigation_unique_identifier` varchar(36) NOT NULL,
  `is_self_defence` tinyint(1) NOT NULL,
  `corpse_clue_investigation_uuid` varchar(36) DEFAULT NULL,
  `death_cause` varchar(128) NOT NULL,
  PRIMARY KEY (`investigation_unique_identifier`),
  KEY `idx_murder-investigations_investigation_unique_identifier` (`investigation_unique_identifier`),
  KEY `idx_murder-investigations_corpse_clue_investigation_uuid` (`corpse_clue_investigation_uuid`),
  CONSTRAINT `fk_murder-investigations_investigation_unique_identifier` FOREIGN KEY (`investigation_unique_identifier`) REFERENCES `investigations` (`investigation_unique_identifier`) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `player_corpse_clues` (
  `key_name` varchar(128) NOT NULL,
  `namespace` varchar(64) NOT NULL,
  `name` varchar(128) NOT NULL,
  `description` text NOT NULL,
  `investigation_uuid` varchar(36) NOT NULL,
  `clue_unique_identifier` varchar(36) NOT NULL,
  `clue_type` varchar(64) NOT NULL,
  `world_unique_identifier` varchar(36) NOT NULL,
  `clue_x_location` double NOT NULL,
  `clue_y_location` double NOT NULL,
  `clue_z_location` double NOT NULL,
  `clue_yaw` float NOT NULL,
  `clue_pitch` float NOT NULL,
  `owner_entity_unique_identifier` varchar(36) DEFAULT NULL,
  `time_of_death_epoch_ms` bigint(20) NOT NULL,
  `skin_value` text DEFAULT NULL,
  `skin_signature` text DEFAULT NULL,
  PRIMARY KEY (`clue_unique_identifier`),
  UNIQUE KEY `idx_player_corpse_clues_clue_unique_identifier` (`clue_unique_identifier`),
  KEY `fk_player_corpse_clues_investigation_uuid` (`investigation_uuid`),
  KEY `idx_player_corpse_clues_owner_entity_unique_identifier` (`owner_entity_unique_identifier`),
  CONSTRAINT `fk_player_corpse_clues_investigation_uuid` FOREIGN KEY (`investigation_uuid`) REFERENCES `investigations` (`investigation_unique_identifier`) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `player_kill_pairs` (
  `pair_uuid` varchar(36) NOT NULL,
  `killer_unique_identifier` varchar(36) NOT NULL,
  `victim_unique_identifier` varchar(36) NOT NULL,
  `kill_count` int(11) NOT NULL,
  `last_decay_at_epoch_ms` bigint(20) NOT NULL,
  PRIMARY KEY (`pair_uuid`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `player_kill_totals` (
  `killer_unique_identifier` varchar(36) NOT NULL,
  `kill_count` int(11) NOT NULL,
  `last_decay_at_epoch_ms` bigint(20) NOT NULL,
  PRIMARY KEY (`killer_unique_identifier`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `player_settings` (
  `player_unique_identifier` varchar(36) NOT NULL,
  `performance_mode` tinyint(1) NOT NULL,
  `consent_to_kills` tinyint(1) NOT NULL,
  PRIMARY KEY (`player_unique_identifier`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `police_records` (
  `player_unique_identifier` varchar(36) NOT NULL,
  `created_at_epoch_ms` bigint(20) NOT NULL,
  PRIMARY KEY (`player_unique_identifier`),
  KEY `idx_police_records_player_unique_identifier` (`player_unique_identifier`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `record_void_charges` (
  `change_uuid` varchar(36) NOT NULL,
  `void_uuid` varchar(36) NOT NULL,
  `criminal_unique_identifier` varchar(36) NOT NULL,
  `investigation_unique_identifier` varchar(36) DEFAULT NULL,
  `changed_at_epoch_ms` bigint(20) NOT NULL,
  `wanted_points` int(11) NOT NULL,
  `sentence_minutes` int(11) DEFAULT NULL,
  `fine_cents` bigint(20) DEFAULT NULL,
  `reason` text DEFAULT NULL,
  `judged_window_ms` bigint(20) DEFAULT NULL,
  `judged_share` double DEFAULT NULL,
  `judged_defend_others` tinyint(1) DEFAULT NULL,
  `victim_unique_identifier` varchar(36) DEFAULT NULL,
  PRIMARY KEY (`change_uuid`),
  KEY `idx_record_void_charges_void_uuid` (`void_uuid`),
  CONSTRAINT `fk_record_void_charges_void_uuid` FOREIGN KEY (`void_uuid`) REFERENCES `record_voids` (`void_uuid`) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `replay_sessions` (
  `viewer_unique_identifier` varchar(36) NOT NULL,
  `investigation_unique_identifier` varchar(36) NOT NULL,
  `world_unique_identifier` varchar(36) NOT NULL,
  `x` double NOT NULL,
  `y` double NOT NULL,
  `z` double NOT NULL,
  `yaw` double NOT NULL,
  `pitch` double NOT NULL,
  `original_gamemode` varchar(16) NOT NULL,
  `started_at_epoch_ms` bigint(20) NOT NULL,
  PRIMARY KEY (`viewer_unique_identifier`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `schema_version` (
  `version` int(11) NOT NULL,
  `description` varchar(255) NOT NULL,
  `applied_at` timestamp NOT NULL DEFAULT current_timestamp(),
  PRIMARY KEY (`version`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `step_in_notices` (
  `investigation_uuid` varchar(36) NOT NULL,
  `attacker_uuid` varchar(36) NOT NULL,
  `victim_uuid` varchar(36) NOT NULL,
  `bystander_uuid` varchar(36) NOT NULL,
  `told_at_epoch_ms` bigint(20) NOT NULL,
  PRIMARY KEY (`investigation_uuid`,`attacker_uuid`,`victim_uuid`,`bystander_uuid`),
  CONSTRAINT `fk_step_in_notices_investigation_uuid` FOREIGN KEY (`investigation_uuid`) REFERENCES `investigations` (`investigation_unique_identifier`) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `tameable_corpse_clues` (
  `key_name` varchar(128) NOT NULL,
  `namespace` varchar(64) NOT NULL,
  `name` varchar(128) NOT NULL,
  `description` text NOT NULL,
  `investigation_uuid` varchar(36) NOT NULL,
  `clue_unique_identifier` varchar(36) NOT NULL,
  `clue_type` varchar(64) NOT NULL,
  `world_unique_identifier` varchar(36) NOT NULL,
  `clue_x_location` double NOT NULL,
  `clue_y_location` double NOT NULL,
  `clue_z_location` double NOT NULL,
  `clue_yaw` float NOT NULL,
  `clue_pitch` float NOT NULL,
  `owner_entity_unique_identifier` varchar(36) DEFAULT NULL,
  `time_of_death_epoch_ms` bigint(20) NOT NULL,
  `entity_uuid` varchar(36) NOT NULL,
  `entity_type` varchar(64) NOT NULL,
  `tameable_owner_uuid` varchar(36) NOT NULL,
  `pet_serialized_component_name` varchar(128) NOT NULL,
  `collar_color` varchar(32) NOT NULL,
  PRIMARY KEY (`clue_unique_identifier`),
  UNIQUE KEY `idx_tameable_corpse_clues_clue_unique_identifier` (`clue_unique_identifier`),
  KEY `fk_tameable_corpse_clues_investigation_uuid` (`investigation_uuid`),
  KEY `idx_tameable_corpse_clues_owner_entity_unique_identifier` (`owner_entity_unique_identifier`),
  KEY `idx_tameable_corpse_clues_entity_uuid` (`entity_uuid`),
  KEY `idx_tameable_corpse_clues_entity_type` (`entity_type`),
  KEY `idx_tameable_corpse_clues_tameable_owner_uuid` (`tameable_owner_uuid`),
  CONSTRAINT `fk_tameable_corpse_clues_investigation_uuid` FOREIGN KEY (`investigation_uuid`) REFERENCES `investigations` (`investigation_unique_identifier`) ON DELETE CASCADE ON UPDATE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE `wanted_level_history` (
  `change_uuid` varchar(36) NOT NULL,
  `criminal_unique_identifier` varchar(36) NOT NULL,
  `changed_at_epoch_ms` bigint(20) NOT NULL,
  `previous_wanted_level` int(11) NOT NULL,
  `new_wanted_level` int(11) NOT NULL,
  `actor_identifier` varchar(255) DEFAULT NULL,
  `reason` text DEFAULT NULL,
  `investigation_unique_identifier` varchar(36) DEFAULT NULL,
  `metadata` text DEFAULT NULL,
  `sentence_minutes` int(11) DEFAULT NULL,
  `removes_change_uuid` varchar(36) DEFAULT NULL,
  `fine_cents` bigint(20) DEFAULT NULL,
  `judged_window_ms` bigint(20) DEFAULT NULL,
  `judged_share` double DEFAULT NULL,
  `judged_defend_others` tinyint(1) DEFAULT NULL,
  `victim_unique_identifier` varchar(36) DEFAULT NULL,
  PRIMARY KEY (`change_uuid`),
  KEY `idx_wanted_level_history_criminal_unique_identifier` (`criminal_unique_identifier`),
  KEY `idx_wanted_level_history_investigation_unique_identifier` (`investigation_unique_identifier`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
