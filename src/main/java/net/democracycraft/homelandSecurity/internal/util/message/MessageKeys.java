package net.democracycraft.homelandSecurity.internal.util.message;

/**
 * The keys in {@code messages.yml}, so a typo is a compile error rather than a message that renders
 * as its own key in front of a player.
 */
public final class MessageKeys {

    private MessageKeys() {
    }

    // common
    public static final String NOTIFICATION_INBOX_TITLE = "common.notification-inbox-title";
    public static final String COMMON_CONSOLE_NEEDS_PLAYER = "common.console-needs-player";
    public static final String COMMON_PLAYER_NOT_FOUND = "common.player-not-found";
    public static final String COMMON_PLAYER_LOOKUP_FAILED = "common.player-lookup-failed";
    public static final String COMMON_JAIL_SYSTEM_LOADING = "common.jail-system-loading";

    // reload
    public static final String RELOAD_STARTED = "reload.started";
    public static final String RELOAD_FINISHED = "reload.finished";
    public static final String RELOAD_FINISHED_WITHOUT_TOOLS = "reload.finished-without-tools";
    public static final String RELOAD_JAIL_HISTORY_LOADED = "reload.jail-history-loaded";
    public static final String RELOAD_SCANNER_LOCATIONS_LOADED = "reload.scanner-locations-loaded";
    public static final String RELOAD_FAILED = "reload.failed";

    // bail
    public static final String BAIL_HEADER = "bail.header";
    public static final String BAIL_REMAINING = "bail.remaining";
    public static final String BAIL_PRICE = "bail.price";
    public static final String BAIL_OWN_NO_PERMISSION = "bail.own-bail-no-permission";
    public static final String BAIL_OTHERS_NO_PERMISSION = "bail.others-bail-no-permission";

    // sentence
    public static final String SENTENCE_HEADER = "sentence.header";
    public static final String SENTENCE_STATUS = "sentence.status";
    public static final String SENTENCE_REMAINING = "sentence.remaining";
    public static final String SENTENCE_JAIL = "sentence.jail";
    public static final String SENTENCE_REASON = "sentence.reason";
    public static final String SENTENCE_OTHERS_NO_PERMISSION = "sentence.others-no-permission";
    public static final String SENTENCE_STATE_SERVING = "sentence.state.serving";
    public static final String SENTENCE_STATE_PAUSED = "sentence.state.paused";
    public static final String SENTENCE_STATE_FUGITIVE = "sentence.state.fugitive";

    // steps
    public static final String STEPS_PLAYERS_ONLY = "steps.players-only";
    public static final String STEPS_SYSTEM_LOADING = "steps.system-loading";
    public static final String STEPS_ACTION_BAR_ENABLED = "steps.action-bar-enabled";
    public static final String STEPS_ACTION_BAR_DISABLED = "steps.action-bar-disabled";
    // investigation
    public static final String INVESTIGATION_LOADING = "investigation.loading";
    public static final String INVESTIGATION_NOT_VIEWABLE = "investigation.not-viewable";
    public static final String INVESTIGATION_STATUS_OVERRIDE = "investigation.status-override";
    public static final String INVESTIGATION_UNKNOWN_TYPE = "investigation.unknown-type";
    public static final String INVESTIGATION_HEADER = "investigation.header";
    public static final String INVESTIGATION_REFERENCE = "investigation.reference";
    public static final String INVESTIGATION_STATUS = "investigation.status";
    public static final String INVESTIGATION_CLUES = "investigation.clues";
    public static final String INVESTIGATION_SUSPECTS = "investigation.suspects";
    public static final String INVESTIGATION_VICTIM = "investigation.victim";
    public static final String INVESTIGATION_CRIME_LOCATION = "investigation.crime-location";
    public static final String INVESTIGATION_LIST_EMPTY = "investigation.list-empty";
    public static final String INVESTIGATION_LIST_HEADER = "investigation.list-header";
    public static final String INVESTIGATION_LIST_ENTRY = "investigation.list-entry";
    public static final String INVESTIGATION_LIST_TOTAL = "investigation.list-total";
    public static final String INVESTIGATION_PET_KILLED = "investigation.pet-killed";

    // admin: scanner
    public static final String ADMIN_SCAN_PLAYERS_ONLY = "admin.scanner.players-only";
    public static final String ADMIN_SCAN_LOOK_AT_BLOCK = "admin.scanner.look-at-block";
    public static final String ADMIN_SCAN_ALREADY_THERE = "admin.scanner.already-there";
    public static final String ADMIN_SCAN_ADDING = "admin.scanner.adding";
    public static final String ADMIN_SCAN_ADDED = "admin.scanner.added";
    public static final String ADMIN_SCAN_ADD_FAILED = "admin.scanner.add-failed";
    public static final String ADMIN_SCAN_REMOVING = "admin.scanner.removing";
    public static final String ADMIN_SCAN_REMOVED = "admin.scanner.removed";
    public static final String ADMIN_SCAN_NONE_THERE = "admin.scanner.none-there";
    public static final String ADMIN_SCAN_REMOVE_FAILED = "admin.scanner.remove-failed";

    // admin: wanted
    public static final String ADMIN_WANTED_POINTS_TOO_LOW = "admin.wanted.charge-needs-a-point";
    public static final String ADMIN_WANTED_MINUTES_NEGATIVE = "admin.wanted.minutes-negative";
    public static final String ADMIN_WANTED_CHARGES_HEADER = "admin.wanted.charge-list-header";
    public static final String ADMIN_WANTED_CHARGE_LINE = "admin.wanted.charge-list-line";
    public static final String ADMIN_WANTED_NO_CHARGES = "admin.wanted.charge-list-empty";
    public static final String ADMIN_WANTED_CHARGE_NOT_FOUND = "admin.wanted.charge-reason-not-found";
    public static final String ADMIN_WANTED_CHARGE_TOOLTIP = "admin.wanted.charge-list-tooltip";
    public static final String ADMIN_WANTED_CHARGE_DELETE_PREVIEW = "admin.wanted.charge-delete-preview";
    public static final String ADMIN_WANTED_CHARGE_DELETE_FINES = "admin.wanted.charge-delete-fines";
    public static final String ADMIN_WANTED_CHARGE_DELETE_CONFIRM_HINT = "admin.wanted.charge-delete-confirm";
    public static final String ADMIN_WANTED_CHARGE_DELETED = "admin.wanted.charge-deleted";
    public static final String ADMIN_WANTED_KEPT_JAILING = "admin.wanted.kept-jailing";
    public static final String ADMIN_WANTED_KEPT_JAILING_REASON_NOT_FOUND = "admin.wanted.kept-jailing-reason-not-found";
    public static final String ADMIN_WANTED_ERASER_UNAVAILABLE = "admin.wanted.eraser-unavailable";
    public static final String ADMIN_WANTED_LEVEL_UPDATED = "admin.wanted.level-updated";
    public static final String ADMIN_WANTED_SAVE_FAILED = "admin.wanted.save-failed";
    public static final String ADMIN_WANTED_RECORD_LOAD_FAILED = "admin.wanted.record-load-failed";

    // admin: sentence
    public static final String ADMIN_SENT_NOT_SERVING = "admin.sentence.not-serving";
    public static final String ADMIN_SENT_ADJUST_FAILED = "admin.sentence.adjust-failed";
    public static final String ADMIN_SENT_ADJUSTED = "admin.sentence.adjusted";
    public static final String ADMIN_SENT_ENDED = "admin.sentence.ended";

    // admin: minigame
    public static final String ADMIN_MG_ALL_PAUSED = "admin.minigame.all-paused";
    public static final String ADMIN_MG_ALL_RESUMED = "admin.minigame.all-resumed";
    public static final String ADMIN_MG_ALL_CANCELLED = "admin.minigame.all-cancelled";
    public static final String ADMIN_MG_NOT_RUNNING = "admin.minigame.not-running";
    public static final String ADMIN_MG_NOT_PAUSED = "admin.minigame.not-paused";
    public static final String ADMIN_MG_PAUSED_FOR = "admin.minigame.paused-for";
    public static final String ADMIN_MG_RESUMED_FOR = "admin.minigame.resumed-for";
    public static final String ADMIN_MG_CANCELLED_FOR = "admin.minigame.cancelled-for";
    public static final String ADMIN_MG_FORCE_WON_FOR = "admin.minigame.force-won-for";
    public static final String ADMIN_MG_FORCE_LOST_FOR = "admin.minigame.force-lost-for";
    public static final String ADMIN_MG_NONE_ACTIVE = "admin.minigame.none-active";
    public static final String ADMIN_MG_LIST_HEADER = "admin.minigame.list-header";
    public static final String ADMIN_MG_LIST_ENTRY = "admin.minigame.list-entry";
    public static final String ADMIN_MG_LIST_TOTAL = "admin.minigame.list-total";
    public static final String ADMIN_MG_NONE_FOR_THAT_PLAYER = "admin.minigame.none-for-that-player";
    public static final String ADMIN_MG_NONE_FOR_PLAYER = "admin.minigame.none-for-player";


    // emergency-claim
    public static final String EMERGENCY_CLAIM_ASSIGNED = "emergency-claim.assigned";
    public static final String EMERGENCY_CLAIM_OPEN_LINK = "emergency-claim.open-link";
    public static final String EMERGENCY_CLAIM_NOT_A_DETECTIVE = "emergency-claim.not-a-detective";
    public static final String EMERGENCY_CLAIM_INVESTIGATION_UNAVAILABLE = "emergency-claim.investigation-unavailable";
    public static final String EMERGENCY_CLAIM_ALREADY_DETECTIVE = "emergency-claim.already-detective";
    public static final String EMERGENCY_CLAIM_CASE_TAKEN = "emergency-claim.case-taken";
    public static final String EMERGENCY_CLAIM_AT_LIMIT = "emergency-claim.at-limit";
    public static final String EMERGENCY_CLAIM_PROGRESS_TRACKING_FAILED = "emergency-claim.progress-tracking-failed";
    public static final String EMERGENCY_CLAIM_MENU_FAILED = "emergency-claim.menu-failed";

    // jail
    public static final String JAIL_SENTENCE_TOO_SHORT = "jail.sentence-too-short";
    public static final String JAIL_NO_SOLITARY = "jail.no-solitary";
    public static final String JAIL_NO_TELEPORT_LOCATION = "jail.no-teleport-location";
    public static final String JAIL_CONTACT_STAFF = "jail.contact-staff";
    public static final String JAIL_SENTENCE_NOT_RECORDED = "jail.sentence-not-recorded";
    public static final String JAIL_MARKED_FUGITIVE = "jail.marked-fugitive";
    public static final String JAIL_SOLITARY_WELCOME = "jail.solitary-welcome";
    public static final String JAIL_FUGITIVE_STILL_WANTED = "jail.fugitive-still-wanted";
    public static final String JAIL_RECAPTURED_WITH_TIME_AT_LARGE = "jail.recaptured-with-time-at-large";

    // surrender
    public static final String SURRENDER_PLAYERS_ONLY = "surrender.players-only";
    public static final String SURRENDER_NO_PERMISSION = "surrender.no-permission";
    public static final String SURRENDER_DISABLED = "surrender.disabled";
    public static final String SURRENDER_NOT_WANTED = "surrender.not-wanted";
    public static final String SURRENDER_NOT_IN_PROCESSING_ROOM = "surrender.not-in-processing-room";
    public static final String SURRENDER_ALREADY_SERVING = "surrender.already-serving";
    public static final String SURRENDER_FUGITIVE_REFUSED = "surrender.fugitive-refused";
    public static final String SURRENDER_NO_JAIL = "surrender.no-jail";
    public static final String SURRENDER_MENU_FAILED = "surrender.menu-failed";
    public static final String SURRENDER_FAILED = "surrender.failed";

    // tool
    public static final String TOOL_PLAYERS_ONLY = "tool.players-only";
    public static final String TOOL_NO_PERMISSION = "tool.no-permission";
    public static final String TOOL_NOT_FOUND = "tool.not-found";
    public static final String TOOL_NOT_AN_ITEM = "tool.not-an-item";

    // admin: config
    public static final String ADMIN_CFG_NOT_REGISTERED = "admin.config.not-registered";
    public static final String ADMIN_CFG_UNKNOWN = "admin.config.unknown";
    public static final String ADMIN_CFG_INSPECT_FAILED = "admin.config.inspect-failed";
    public static final String ADMIN_CFG_HEADER = "admin.config.header";
    public static final String ADMIN_CFG_FILE = "admin.config.file";
    public static final String ADMIN_CFG_FILE_MISSING = "admin.config.file-missing";
    public static final String ADMIN_CFG_SYNTAX_OK = "admin.config.syntax-ok";
    public static final String ADMIN_CFG_SYNTAX_FAILED = "admin.config.syntax-failed";
    public static final String ADMIN_CFG_FIELDS_HEADER = "admin.config.fields-header";
    public static final String ADMIN_CFG_UNKNOWN_KEYS = "admin.config.unknown-keys";

    // admin.shots
    public static final String ADMIN_SHOTS_HEADER = "admin.shots.header";
    public static final String ADMIN_SHOTS_FIREARMS = "admin.shots.firearms";
    public static final String ADMIN_SHOTS_JUDGED = "admin.shots.judged";
    public static final String ADMIN_SHOTS_DROPPED = "admin.shots.dropped";
    public static final String ADMIN_SHOTS_IN_FLIGHT = "admin.shots.in-flight";

    // admin: investigation
    public static final String ADMIN_INV_STATUS_NO_PERMISSION = "admin.investigation.status-no-permission";
    public static final String ADMIN_INV_STATUS_UPDATED = "admin.investigation.status-updated";
    public static final String ADMIN_INV_DELETE_WARNING = "admin.investigation.delete-warning";
    public static final String ADMIN_INV_DELETE_CONFIRM_HINT = "admin.investigation.delete-confirm-hint";
    public static final String ADMIN_INV_DELETED = "admin.investigation.deleted";
    public static final String ADMIN_INV_DELETE_ROWS_FAILED = "admin.investigation.delete-rows-failed";
    public static final String ADMIN_INV_DELETE_RECORDS_PREVIEW = "admin.investigation.delete-records-preview";
    public static final String ADMIN_INV_DELETE_RECORDS_FINES = "admin.investigation.delete-records-fines";
    public static final String ADMIN_INV_DELETE_KEPT_JAILING = "admin.investigation.delete-kept-jailing";
    public static final String ADMIN_INV_RECORDS_ERASED = "admin.investigation.records-erased";
    public static final String ADMIN_INV_KEPT_JAILING_REASON_NOT_FOUND = "admin.investigation.kept-jailing-reason-not-found";
    public static final String ADMIN_INV_RECORDS_ERASE_FAILED = "admin.investigation.records-erase-failed";
    public static final String ADMIN_INV_PROGRESS_UPDATED = "admin.investigation.progress-updated";
    public static final String ADMIN_INV_DETECTIVE_NOT_ON_CASE = "admin.investigation.detective-not-on-case";
    public static final String ADMIN_INV_DETECTIVE_ALREADY_ON_CASE = "admin.investigation.detective-already-on-case";
    public static final String ADMIN_INV_DETECTIVE_ADDED = "admin.investigation.detective-added";
    public static final String ADMIN_INV_DETECTIVE_REMOVED = "admin.investigation.detective-removed";
    public static final String ADMIN_INV_DETECTIVE_NONE_LEFT = "admin.investigation.detective-none-left";
    public static final String ADMIN_CLUES_PLAYERS_ONLY = "admin.investigation.clues-players-only";
    public static final String ADMIN_CLUES_NONE = "admin.investigation.clues-none";
    public static final String ADMIN_CLUES_GIVEN = "admin.investigation.clues-given";
    public static final String ADMIN_SEARCH_NO_QUERY = "admin.investigation.search-no-query";

    // emergency
    public static final String EMERGENCY_REJECT_OPEN = "emergency.reject-open";
    public static final String EMERGENCY_REJECT_SEARCHED = "emergency.reject-searched";
    public static final String EMERGENCY_REJECT_SOLVED = "emergency.reject-solved";
    public static final String EMERGENCY_REJECT_COLD = "emergency.reject-cold";
    public static final String EMERGENCY_REJECT_OTHER = "emergency.reject-other";
    public static final String EMERGENCY_TARGETING_UNAVAILABLE = "emergency.targeting-unavailable";
    public static final String EMERGENCY_SUBMIT_PLAYERS_ONLY = "emergency.submit-players-only";
    public static final String EMERGENCY_SEND_NO_PERMISSION = "emergency.send-no-permission";
    public static final String EMERGENCY_SUBMITTED = "emergency.submitted";
    public static final String EMERGENCY_SUBMIT_FAILED = "emergency.submit-failed";
    public static final String EMERGENCY_NO_CORPSE_TARGETED = "emergency.no-corpse-targeted";
    public static final String EMERGENCY_SELF_REPORT_AVAILABLE = "emergency.self-report-available";
    public static final String EMERGENCY_SELF_REPORT_EXPIRED = "emergency.self-report-expired";
    public static final String EMERGENCY_MENU_PLAYERS_ONLY = "emergency.menu-players-only";
    public static final String EMERGENCY_MENU_UNAVAILABLE = "emergency.menu-unavailable";
    public static final String EMERGENCY_LIST_HEADER = "emergency.list-header";
    public static final String EMERGENCY_LIST_ENTRY = "emergency.list-entry";
    public static final String EMERGENCY_REPORT_HEADER = "emergency.report-header";
    public static final String EMERGENCY_REPORT_CASE = "emergency.report-case";
    public static final String EMERGENCY_REPORT_REPORTER = "emergency.report-reporter";
    public static final String EMERGENCY_REPORT_CREATED = "emergency.report-created";
    public static final String EMERGENCY_REPORT_NOT_FOUND = "emergency.report-not-found";

    // record
    public static final String RECORD_CONSOLE_NEEDS_PLAYER = "record.console-needs-player";
    public static final String RECORD_NO_PERMISSION = "record.no-permission";
    public static final String RECORD_POLICE_HEADER = "record.police-header";
    public static final String RECORD_CRIMINAL_HEADER = "record.criminal-header";
    public static final String RECORD_CREATED = "record.created";
    public static final String RECORD_COMPLETED_INVESTIGATIONS = "record.completed-investigations";
    public static final String RECORD_INVOLVED_INVESTIGATIONS = "record.involved-investigations";
    public static final String RECORD_WANTED_LEVEL = "record.wanted-level";
    public static final String RECORD_POLICE_LOAD_FAILED = "record.police-load-failed";
    public static final String RECORD_CRIMINAL_LOAD_FAILED = "record.criminal-load-failed";

    // wanted
    public static final String WANTED_PLAYERS_ONLY = "wanted.players-only";
    public static final String WANTED_RECORDS_LOADING = "wanted.records-loading";
    public static final String WANTED_LIST_NO_PERMISSION = "wanted.list-no-permission";
    public static final String WANTED_CREATE_NO_PERMISSION = "wanted.create-no-permission";
    public static final String WANTED_RESOLVE_FAILED = "wanted.resolve-failed";

    public static final String STEPS_NOW_FOLLOWING = "steps.now-following";
    public static final String STEPS_NOT_A_DETECTIVE = "steps.not-a-detective";

    // record
    public static final String RECORD_NO_COMPLETED_INVESTIGATIONS = "record.no-completed-investigations";
    public static final String RECORD_ENTRY_TITLE = "record.entry-title";
    public static final String RECORD_ENTRY_STATUS = "record.entry-status";
    public static final String RECORD_ENTRY_CLUES = "record.entry-clues";

    // wanted
    public static final String WANTED_ENTRY_SAVE_FAILED = "wanted.entry-save-failed";

    // jail
    public static final String JAIL_TARGET_OFFLINE = "jail.target-offline";
    public static final String JAIL_NO_LONGER_CUFFED = "jail.no-longer-cuffed";
    public static final String JAIL_CUFFED = "jail.cuffed";
    public static final String JAIL_UNCUFFED = "jail.uncuffed";
    public static final String JAIL_NO_TELEPORT_CUFFED = "jail.no-teleport-cuffed";
    public static final String JAIL_NO_TELEPORT_PROCESSING = "jail.no-teleport-processing";

    // investigation
    public static final String INVESTIGATION_GUIDED_TO_SCENE = "investigation.guided-to-scene";
    public static final String INVESTIGATION_SCENE_GUIDANCE_UNAVAILABLE = "investigation.scene-guidance-unavailable";
    public static final String INVESTIGATION_CLOSED = "investigation.closed";
    public static final String INVESTIGATION_ALREADY_REPORTED = "investigation.already-reported";

    // steps
    public static final String STEPS_NOW_FOLLOWING_THIS = "steps.now-following-this";
    public static final String STEPS_NEXT_UNSEARCHED = "steps.next-unsearched";

    // tool
    public static final String TOOL_TASER_NO_PERMISSION = "tool.taser-no-permission";

    // minigame
    public static final String MINIGAME_FORCE_WON = "minigame.force-won";
    public static final String MINIGAME_FORCE_LOST = "minigame.force-lost";

    // clue
    public static final String CLUE_NO_DETAIL_VIEW = "clue.no-detail-view";

    // search
    public static final String SEARCH_ALREADY_SEARCHED = "search.already-searched";
    public static final String SEARCH_ALREADY_IN_MINIGAME = "search.already-in-minigame";
    public static final String SEARCH_NOT_DETECTIVE = "search.not-detective";
    public static final String SEARCH_NO_PERMISSION = "search.no-permission";
    public static final String SEARCH_MENU_FAILED = "search.menu-failed";
    public static final String SEARCH_NOT_SEARCHABLE_UNREPORTED = "search.not-searchable-unreported";
    public static final String SEARCH_NOT_SEARCHABLE_UNCLAIMED = "search.not-searchable-unclaimed";
    public static final String SEARCH_NOT_SEARCHABLE_SEARCHED = "search.not-searchable-searched";
    public static final String SEARCH_NOT_SEARCHABLE_SOLVED = "search.not-searchable-solved";
    public static final String SEARCH_NOT_SEARCHABLE_COLD = "search.not-searchable-cold";
    public static final String SEARCH_NOT_SEARCHABLE_OTHER = "search.not-searchable-other";
    public static final String SEARCH_CLUES_UNREACHABLE_GRANTED = "search.clues-unreachable-granted";

    // scanner
    public static final String SCANNER_UNAVAILABLE = "scanner.unavailable";
    public static final String WANTED_WORLD_BLACKLISTED = "wanted.world-blacklisted";
    public static final String WANTED_WORLD_EJECTED = "wanted.world-ejected";
    public static final String WANTED_LOAD_FAILED = "wanted.load-failed";
    public static final String BAIL_PAY_FAILED = "bail.pay-failed";
    public static final String SCANNER_NOTHING_CARRIED = "scanner.nothing-carried";
    public static final String SCANNER_RESULT_CASE_LINE = "scanner.result-case-line";
    public static final String SCANNER_REFUSED_CASE_CLOSED = "scanner.refused-case-closed";
    public static final String SCANNER_REFUSED_NOT_DETECTIVE = "scanner.refused-not-detective";
    public static final String SCANNER_REFUSED_UNKNOWN = "scanner.refused-unknown";

    // processing
    public static final String PROCESSING_RECORD_LOAD_FAILED_FOR = "processing.record-load-failed-for";
    public static final String PROCESSING_QUIT_IN_CUSTODY = "processing.quit-in-custody";
    public static final String PROCESSING_NOT_WANTED = "processing.not-wanted";
    public static final String PROCESSING_JAIL_MENU_FAILED = "processing.jail-menu-failed";
    public static final String PROCESSING_PLAYERS_ONLY = "processing.players-only";
    public static final String PROCESSING_GUIDE_OFF = "processing.guide-off";
    public static final String PROCESSING_GUIDE_NOT_RUNNING = "processing.guide-not-running";
    public static final String PROCESSING_NO_ROOMS = "processing.no-rooms";


    // killlimit
    public static final String KILL_LIMIT_PAIR_REACHED = "killlimit.pair-reached";
    public static final String KILL_LIMIT_TOTAL_REACHED = "killlimit.total-reached";
    public static final String KILL_LIMIT_PAIR_BLOCKED = "killlimit.pair-blocked";
    public static final String KILL_LIMIT_TOTAL_BLOCKED = "killlimit.total-blocked";

    // replay
    public static final String REPLAY_PREPARING = "replay.preparing";
    public static final String REPLAY_STARTED = "replay.started";
    public static final String REPLAY_JOINED = "replay.joined";
    public static final String REPLAY_NOT_ALLOWED = "replay.not-allowed";
    public static final String REPLAY_LEFT = "replay.left";
    public static final String REPLAY_FINISHED = "replay.finished";
    public static final String REPLAY_PAUSED = "replay.paused";
    public static final String REPLAY_RESUMED = "replay.resumed";
    public static final String REPLAY_REVERSED = "replay.reversed";
    public static final String REPLAY_SPEED_SET = "replay.speed-set";
    public static final String REPLAY_NOT_VIEWING = "replay.not-viewing";
    public static final String REPLAY_ALREADY_VIEWING = "replay.already-viewing";
    public static final String REPLAY_NOTHING_TO_REPLAY = "replay.nothing-to-replay";
    public static final String REPLAY_UNSUPPORTED_TYPE = "replay.unsupported-type";
    public static final String REPLAY_NO_TELEPORT = "replay.no-teleport";
    public static final String REPLAY_RESTORED = "replay.restored";
    public static final String REPLAY_FAILED = "replay.failed";
    public static final String REPLAY_PAUSES_ON = "replay.pauses-on";
    public static final String REPLAY_PAUSES_OFF = "replay.pauses-off";
    public static final String REPLAY_RELOADED = "replay.reloaded";
    public static final String REPLAY_CAMERA_SEATED = "replay.camera-seated";
    public static final String REPLAY_CAMERA_UNAVAILABLE = "replay.camera-unavailable";
    public static final String REPLAY_CAMERA_FREECAM = "replay.camera-freecam";
    public static final String REPLAY_CAMERA_LOCKED = "replay.camera-locked";
    public static final String REPLAY_CAMERA_SPECTATING = "replay.camera-spectating";
    public static final String REPLAY_CAMERA_SPECTATE_ENDED = "replay.camera-spectate-ended";
    public static final String REPLAY_CAMERA_NOT_SEATED = "replay.camera-not-seated";
    public static final String REPLAY_CAMERA_UNKNOWN_ACTOR = "replay.camera-unknown-actor";
    public static final String REPLAY_CAMERA_ACTOR_OFF_STAGE = "replay.camera-actor-off-stage";
    public static final String REPLAY_SETTINGS_ADJUSTING = "replay.settings-adjusting";

    // performance
    public static final String PERFORMANCE_ON = "performance.on";
    public static final String PERFORMANCE_OFF = "performance.off";
    public static final String PERFORMANCE_PLAYERS_ONLY = "performance.players-only";

    // consent
    public static final String CONSENT_ON = "consent.on";
    public static final String CONSENT_OFF = "consent.off";
    public static final String CONSENT_STATUS_ON = "consent.status-on";
    public static final String CONSENT_STATUS_OFF = "consent.status-off";
    public static final String CONSENT_STATUS_ON_OTHER = "consent.status-on-other";
    public static final String CONSENT_STATUS_OFF_OTHER = "consent.status-off-other";
    public static final String CONSENT_TARGET_OFFLINE = "consent.target-offline";
    public static final String CONSENT_IN_COMBAT = "consent.in-combat";
    public static final String CONSENT_PLAYERS_ONLY = "consent.players-only";

    // fight
    public static final String FIGHT_STARTED_ATTACKER = "fight.started-attacker";
    public static final String FIGHT_STARTED_ATTACKER_SHOT = "fight.started-attacker-shot";
    public static final String FIGHT_STARTED_ATTACKER_UNARMED = "fight.started-attacker-unarmed";
    public static final String FIGHT_STARTED_VICTIM = "fight.started-victim";
    public static final String FIGHT_STARTED_VICTIM_SHOT = "fight.started-victim-shot";
    public static final String FIGHT_STARTED_VICTIM_UNARMED = "fight.started-victim-unarmed";
    public static final String FIGHT_DEFEND_OTHERS = "fight.defend-others";

    // duel
    public static final String DUEL_CHALLENGE_SENT = "duel.challenge-sent";
    public static final String DUEL_CHALLENGED = "duel.challenged";
    public static final String DUEL_ACCEPT_BUTTON = "duel.accept-button";
    public static final String DUEL_DECLINE_BUTTON = "duel.decline-button";
    public static final String DUEL_STARTED = "duel.started";
    public static final String DUEL_DECLINED = "duel.declined";
    public static final String DUEL_DECLINED_BY = "duel.declined-by";
    public static final String DUEL_ENDING_SOON = "duel.ending-soon";
    public static final String DUEL_ENDED_TIME = "duel.ended-time";
    public static final String DUEL_ENDED_DEATH = "duel.ended-death";
    public static final String DUEL_ENDED_BY = "duel.ended-by";
    public static final String DUEL_ENDED_BY_YOU = "duel.ended-by-you";
    public static final String DUEL_ENDED_QUIT = "duel.ended-quit";
    public static final String DUEL_STATUS_NONE = "duel.status-none";
    public static final String DUEL_STATUS_DUELLING = "duel.status-duelling";
    public static final String DUEL_NO_CHALLENGE = "duel.no-challenge";
    public static final String DUEL_TARGET_OFFLINE = "duel.target-offline";
    public static final String DUEL_SELF = "duel.self";
    public static final String DUEL_ALREADY_DUELLING = "duel.already-duelling";
    public static final String DUEL_TARGET_DUELLING = "duel.target-duelling";
    public static final String DUEL_IN_COMBAT = "duel.in-combat";
    public static final String DUEL_TARGET_IN_COMBAT = "duel.target-in-combat";
    public static final String DUEL_NOT_DUELLING = "duel.not-duelling";
    public static final String DUEL_PLAYERS_ONLY = "duel.players-only";

    // tracking
    public static final String TRACKING_STARTED = "tracking.started";
    public static final String TRACKING_STOPPED = "tracking.stopped";
    public static final String TRACKING_NOT_RUNNING = "tracking.not-running";
    public static final String TRACKING_TARGET_OFFLINE = "tracking.target-offline";
    public static final String TRACKING_TARGET_LOST = "tracking.target-lost";


    // admin.jail
    public static final String ADMIN_JAIL_PLAYERS_ONLY = "admin.jail.players-only";
    public static final String ADMIN_JAIL_TARGET_OFFLINE = "admin.jail.target-offline";
    public static final String ADMIN_JAIL_USE_SENTENCE = "admin.jail.use-sentence";
    public static final String ADMIN_JAIL_NO_REGIONS = "admin.jail.no-regions";
    public static final String ADMIN_JAIL_MENU_FAILED = "admin.jail.menu-failed";

    // admin.release
    public static final String ADMIN_RELEASE_NOT_SERVING = "admin.release.not-serving";
    public static final String ADMIN_RELEASE_RELEASED = "admin.release.released";
    public static final String ADMIN_RELEASE_FAILED = "admin.release.failed";

    // debt
    public static final String DEBT_LEVIED_PAID = "debt.levied-paid";
    public static final String DEBT_LEVIED_OWING = "debt.levied-owing";
    public static final String DEBT_COLLECTED = "debt.collected";
    public static final String DEBT_COLLECTED_CLEARED = "debt.collected-cleared";
    public static final String DEBT_REFUNDED = "debt.refunded";
    public static final String DEBT_NONE = "debt.none";
    public static final String DEBT_NONE_OTHER = "debt.none-other";
    public static final String DEBT_LIST_HEADER = "debt.list-header";
    public static final String DEBT_LIST_HEADER_OTHER = "debt.list-header-other";
    public static final String DEBT_LIST_LINE = "debt.list-line";
    public static final String DEBT_UNNAMED_GOVERNMENT = "debt.unnamed-government";
    public static final String DEBT_NO_REASON = "debt.no-reason";
    public static final String DEBT_PAY_NOTHING_TAKEN = "debt.pay-nothing-taken";
    public static final String DEBT_UNAVAILABLE = "debt.unavailable";
    public static final String DEBT_PLAYERS_ONLY = "debt.players-only";
    public static final String DEBT_OTHERS_NO_PERMISSION = "debt.others-no-permission";
    public static final String DEBT_FORGIVEN = "debt.forgiven";
}
