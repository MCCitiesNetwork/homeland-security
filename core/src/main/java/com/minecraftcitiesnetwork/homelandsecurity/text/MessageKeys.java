package com.minecraftcitiesnetwork.homelandsecurity.text;

import org.jetbrains.annotations.NotNull;

/**
 * The keys in {@code messages.yml}, so a typo is a compile error rather than a message that renders
 * as its own key in front of a player.
 */
public final class MessageKeys {

    private MessageKeys() {
    }

    // common
    public static final @NotNull String NOTIFICATION_INBOX_TITLE = "common.notification-inbox-title";
    public static final @NotNull String COMMON_CONSOLE_NEEDS_PLAYER = "common.console-needs-player-result";
    public static final @NotNull String COMMON_PLAYER_NOT_FOUND = "common.player-not-found-result";
    public static final @NotNull String COMMON_PLAYER_LOOKUP_FAILED = "common.player-lookup-failed-result";
    public static final @NotNull String COMMON_JAIL_SYSTEM_LOADING = "common.jail-system-loading";

    // reload
    public static final @NotNull String RELOAD_STARTED = "reload.started";
    public static final @NotNull String RELOAD_FINISHED = "reload.finished-line";
    public static final @NotNull String RELOAD_FINISHED_WITHOUT_TOOLS = "reload.finished-without-tools-result";
    public static final @NotNull String RELOAD_JAIL_HISTORY_LOADED = "reload.jail-history-loaded";
    public static final @NotNull String RELOAD_SCANNER_LOCATIONS_LOADED = "reload.scanner-locations-loaded";
    public static final @NotNull String RELOAD_FAILED = "reload.failed";
    public static final @NotNull String RELOAD_FAILED_KEPT = "reload.failed-kept-result";
    public static final @NotNull String RELOAD_FAILED_FILE = "reload.failed-file-result";
    public static final @NotNull String RELOAD_FAILED_STATUS = "reload.failed-status-result";
    public static final @NotNull String RELOAD_FAILED_STATUS_MORE = "reload.failed-status-more-result";

    // bail
    public static final @NotNull String BAIL_HEADER = "bail.header";
    public static final @NotNull String BAIL_REMAINING = "bail.remaining";
    public static final @NotNull String BAIL_PRICE = "bail.price";
    public static final @NotNull String BAIL_OWN_NO_PERMISSION = "bail.own-bail-no-permission";
    public static final @NotNull String BAIL_OTHERS_NO_PERMISSION = "bail.others-bail-no-permission-result";

    // sentence
    public static final @NotNull String SENTENCE_HEADER = "sentence.header";
    public static final @NotNull String SENTENCE_STATUS = "sentence.status";
    public static final @NotNull String SENTENCE_REMAINING = "sentence.remaining";
    public static final @NotNull String SENTENCE_JAIL = "sentence.jail";
    public static final @NotNull String SENTENCE_REASON = "sentence.reason";
    public static final @NotNull String SENTENCE_OTHERS_NO_PERMISSION = "sentence.others-no-permission";
    public static final @NotNull String SENTENCE_STATE_SERVING = "sentence.state.serving";
    public static final @NotNull String SENTENCE_STATE_PAUSED = "sentence.state.paused";
    public static final @NotNull String SENTENCE_STATE_FUGITIVE = "sentence.state.fugitive";

    // steps
    public static final @NotNull String STEPS_PLAYERS_ONLY = "steps.players-only-result";
    public static final @NotNull String STEPS_SYSTEM_LOADING = "steps.system-loading";
    public static final @NotNull String STEPS_ACTION_BAR_ENABLED = "steps.action-bar-enabled";
    public static final @NotNull String STEPS_ACTION_BAR_DISABLED = "steps.action-bar-disabled";
    // investigation
    public static final @NotNull String INVESTIGATION_LOADING = "investigation.loading-result";
    public static final @NotNull String INVESTIGATION_NOT_ON_BOARD = "investigation.not-on-board-result";
    public static final @NotNull String INVESTIGATION_UNKNOWN_TYPE = "investigation.unknown-type-result";
    public static final @NotNull String INVESTIGATION_HEADER = "investigation.header";
    public static final @NotNull String INVESTIGATION_REFERENCE = "investigation.reference";
    public static final @NotNull String INVESTIGATION_STATUS = "investigation.status";
    public static final @NotNull String INVESTIGATION_CLUES = "investigation.clues";
    public static final @NotNull String INVESTIGATION_SUSPECTS = "investigation.suspects";
    public static final @NotNull String INVESTIGATION_VICTIM = "investigation.victim";
    public static final @NotNull String INVESTIGATION_CRIME_LOCATION = "investigation.crime-location";
    public static final @NotNull String INVESTIGATION_LIST_EMPTY = "investigation.list-empty-result";
    public static final @NotNull String INVESTIGATION_LIST_HEADER = "investigation.list-heading";
    public static final @NotNull String INVESTIGATION_LIST_ENTRY = "investigation.list-entry";
    public static final @NotNull String INVESTIGATION_LIST_TOTAL = "investigation.list-total-notice";
    public static final @NotNull String INVESTIGATION_PET_KILLED = "investigation.pet-killed-result";

    // admin: scanner
    public static final @NotNull String ADMIN_SCAN_PLAYERS_ONLY = "admin.scanner.players-only-result";
    public static final @NotNull String ADMIN_SCAN_LOOK_AT_BLOCK = "admin.scanner.look-at-block-result";
    public static final @NotNull String ADMIN_SCAN_ALREADY_THERE = "admin.scanner.already-there";
    public static final @NotNull String ADMIN_SCAN_ADDING = "admin.scanner.adding";
    public static final @NotNull String ADMIN_SCAN_ADDED = "admin.scanner.added";
    public static final @NotNull String ADMIN_SCAN_ADD_FAILED = "admin.scanner.add-failed-result";
    public static final @NotNull String ADMIN_SCAN_REMOVING = "admin.scanner.removing";
    public static final @NotNull String ADMIN_SCAN_REMOVED = "admin.scanner.removed";
    public static final @NotNull String ADMIN_SCAN_NONE_THERE = "admin.scanner.none-there";
    public static final @NotNull String ADMIN_SCAN_REMOVE_FAILED = "admin.scanner.remove-failed-result";

    // admin: wanted
    public static final @NotNull String ADMIN_WANTED_POINTS_TOO_LOW = "admin.wanted.charge-needs-a-point";
    public static final @NotNull String ADMIN_WANTED_MINUTES_NEGATIVE = "admin.wanted.minutes-negative";
    public static final @NotNull String ADMIN_WANTED_CHARGES_HEADER = "admin.wanted.charge-list-heading";
    public static final @NotNull String ADMIN_WANTED_CHARGE_LINE = "admin.wanted.charge-list-line";
    public static final @NotNull String ADMIN_WANTED_NO_CHARGES = "admin.wanted.charge-list-empty";
    public static final @NotNull String ADMIN_WANTED_CHARGE_NOT_FOUND = "admin.wanted.charge-reason-not-found";
    public static final @NotNull String ADMIN_WANTED_CHARGE_TOOLTIP = "admin.wanted.charge-list-tooltip";
    public static final @NotNull String ADMIN_WANTED_CHARGE_DELETE_PREVIEW = "admin.wanted.charge-delete-preview-notice";
    public static final @NotNull String ADMIN_WANTED_CHARGE_DELETE_FINES = "admin.wanted.charge-delete-fines-result";
    public static final @NotNull String ADMIN_WANTED_CHARGE_DELETE_CONFIRM_HINT = "admin.wanted.charge-delete-confirm-result";
    public static final @NotNull String ADMIN_WANTED_CHARGE_DELETED = "admin.wanted.charge-deleted-notice";
    public static final @NotNull String ADMIN_WANTED_KEPT_JAILING = "admin.wanted.kept-jailing-notice";
    public static final @NotNull String ADMIN_WANTED_KEPT_JAILING_REASON_NOT_FOUND = "admin.wanted.kept-jailing-reason-not-found-result";
    public static final @NotNull String ADMIN_WANTED_ERASER_UNAVAILABLE = "admin.wanted.eraser-unavailable";
    public static final @NotNull String ADMIN_WANTED_LEVEL_UPDATED = "admin.wanted.level-updated-result";
    public static final @NotNull String ADMIN_WANTED_SAVE_FAILED = "admin.wanted.save-failed-result";
    public static final @NotNull String ADMIN_WANTED_RECORD_LOAD_FAILED = "admin.wanted.record-load-failed-result";

    // admin: sentence
    public static final @NotNull String ADMIN_SENT_NOT_SERVING = "admin.sentence.not-serving-result";
    public static final @NotNull String ADMIN_SENT_ADJUST_FAILED = "admin.sentence.adjust-failed-result";
    public static final @NotNull String ADMIN_SENT_ADJUSTED = "admin.sentence.adjusted-result";
    public static final @NotNull String ADMIN_SENT_ENDED = "admin.sentence.ended-result";

    // admin: minigame
    public static final @NotNull String ADMIN_MG_ALL_PAUSED = "admin.minigame.all-paused";
    public static final @NotNull String ADMIN_MG_ALL_RESUMED = "admin.minigame.all-resumed";
    public static final @NotNull String ADMIN_MG_ALL_CANCELLED = "admin.minigame.all-cancelled";
    public static final @NotNull String ADMIN_MG_NOT_RUNNING = "admin.minigame.not-running";
    public static final @NotNull String ADMIN_MG_NOT_PAUSED = "admin.minigame.not-paused";
    public static final @NotNull String ADMIN_MG_PAUSED_FOR = "admin.minigame.paused-for-result";
    public static final @NotNull String ADMIN_MG_RESUMED_FOR = "admin.minigame.resumed-for-result";
    public static final @NotNull String ADMIN_MG_CANCELLED_FOR = "admin.minigame.cancelled-for-result";
    public static final @NotNull String ADMIN_MG_FORCE_WON_FOR = "admin.minigame.force-won-for-result";
    public static final @NotNull String ADMIN_MG_FORCE_LOST_FOR = "admin.minigame.force-lost-for-result";
    public static final @NotNull String ADMIN_MG_NONE_ACTIVE = "admin.minigame.none-active";
    public static final @NotNull String ADMIN_MG_LIST_HEADER = "admin.minigame.list-header";
    public static final @NotNull String ADMIN_MG_LIST_ENTRY = "admin.minigame.list-row";
    public static final @NotNull String ADMIN_MG_LIST_TOTAL = "admin.minigame.list-total-notice";
    public static final @NotNull String ADMIN_MG_NONE_FOR_PLAYER = "admin.minigame.none-for-player";


    // emergency-claim
    public static final @NotNull String EMERGENCY_CLAIM_ASSIGNED = "emergency-claim.assigned-result";
    public static final @NotNull String EMERGENCY_CLAIM_OPEN_LABEL = "emergency-claim.open-label";
    public static final @NotNull String EMERGENCY_CLAIM_NOT_A_DETECTIVE = "emergency-claim.not-a-detective";
    public static final @NotNull String EMERGENCY_CLAIM_INVESTIGATION_UNAVAILABLE = "emergency-claim.investigation-unavailable-result";
    public static final @NotNull String EMERGENCY_CLAIM_ALREADY_DETECTIVE = "emergency-claim.already-detective";
    public static final @NotNull String EMERGENCY_CLAIM_CASE_TAKEN = "emergency-claim.case-taken-result";
    public static final @NotNull String EMERGENCY_CLAIM_AT_LIMIT = "emergency-claim.at-limit";
    public static final @NotNull String EMERGENCY_CLAIM_INVOLVED = "emergency-claim.involved-result";
    public static final @NotNull String EMERGENCY_CLAIM_PROGRESS_TRACKING_FAILED = "emergency-claim.progress-tracking-failed";

    // jail
    public static final @NotNull String JAIL_SENTENCE_TOO_SHORT = "jail.sentence-too-short";
    public static final @NotNull String JAIL_RELEASED_ERASED = "jail.released-erased";
    public static final @NotNull String JAIL_RELEASED_TIME_REMOVED = "jail.released-time-removed";
    public static final @NotNull String JAIL_NO_SOLITARY = "jail.no-solitary-result";
    public static final @NotNull String JAIL_NO_TELEPORT_LOCATION = "jail.no-teleport-location-result";
    public static final @NotNull String JAIL_ASK_STAFF = "jail.ask-staff-line";
    public static final @NotNull String JAIL_SENTENCE_NOT_RECORDED = "jail.sentence-not-recorded";
    public static final @NotNull String JAIL_MARKED_FUGITIVE = "jail.marked-fugitive";
    public static final @NotNull String JAIL_SOLITARY_WELCOME = "jail.solitary-welcome";
    public static final @NotNull String JAIL_FUGITIVE_STILL_WANTED = "jail.fugitive-still-wanted";
    public static final @NotNull String JAIL_RECAPTURED_WITH_TIME_AT_LARGE = "jail.recaptured-with-time-at-large-result";

    // surrender
    public static final @NotNull String SURRENDER_PLAYERS_ONLY = "surrender.players-only-result";
    public static final @NotNull String SURRENDER_DISABLED = "surrender.disabled";
    public static final @NotNull String SURRENDER_NOT_WANTED = "surrender.not-wanted";
    public static final @NotNull String SURRENDER_NOT_IN_PROCESSING_ROOM = "surrender.not-in-processing-room";
    public static final @NotNull String SURRENDER_ALREADY_SERVING = "surrender.already-serving";
    public static final @NotNull String SURRENDER_FUGITIVE_REFUSED = "surrender.fugitive-refused";
    public static final @NotNull String SURRENDER_NO_JAIL = "surrender.no-jail";
    public static final @NotNull String SURRENDER_FAILED = "surrender.failed";

    // tool
    public static final @NotNull String TOOL_PLAYERS_ONLY = "tool.players-only-result";
    public static final @NotNull String TOOL_NO_PERMISSION = "tool.no-permission";
    public static final @NotNull String TOOL_NOT_FOUND = "tool.not-found-result";
    public static final @NotNull String TOOL_NOT_AN_ITEM = "tool.not-an-item";
    public static final @NotNull String TOOL_TASER_NO_PERMISSION = "tool.taser-no-permission";
    public static final @NotNull String TOOL_BATON_NO_PERMISSION = "tool.baton-no-permission-line";
    public static final @NotNull String TOOL_CUFFS_NO_PERMISSION_LINE = "tool.cuffs-no-permission-line";
    public static final @NotNull String TOOL_PEPPER_SPRAY_NO_PERMISSION_LINE = "tool.pepper-spray-no-permission-line";
    public static final @NotNull String TOOL_CUFFED_CANNOT_USE_LINE = "tool.cuffed-cannot-use-line";

    // admin: config
    public static final @NotNull String ADMIN_CFG_NOT_REGISTERED = "admin.config.not-registered";
    public static final @NotNull String ADMIN_CFG_UNKNOWN = "admin.config.unknown";
    public static final @NotNull String ADMIN_CFG_INSPECT_FAILED = "admin.config.inspect-failed-result";
    public static final @NotNull String ADMIN_CFG_HEADER = "admin.config.header";
    public static final @NotNull String ADMIN_CFG_FILE = "admin.config.file";
    public static final @NotNull String ADMIN_CFG_FILE_MISSING = "admin.config.file-missing-result";
    public static final @NotNull String ADMIN_CFG_SYNTAX_OK = "admin.config.syntax-ok";
    public static final @NotNull String ADMIN_CFG_SYNTAX_FAILED = "admin.config.syntax-failed-result";
    public static final @NotNull String ADMIN_CFG_FIELDS_HEADER = "admin.config.fields-heading";
    public static final @NotNull String ADMIN_CFG_UNKNOWN_KEYS = "admin.config.unknown-keys";

    // admin.shots
    public static final @NotNull String ADMIN_SHOTS_HEADER = "admin.shots.header";
    public static final @NotNull String ADMIN_SHOTS_FIREARMS = "admin.shots.firearms";
    public static final @NotNull String ADMIN_SHOTS_JUDGED = "admin.shots.judged";
    public static final @NotNull String ADMIN_SHOTS_DROPPED = "admin.shots.dropped-result";
    public static final @NotNull String ADMIN_SHOTS_IN_FLIGHT = "admin.shots.in-flight";

    // admin.audit
    public static final @NotNull String ADMIN_AUDIT_STARTED = "admin.audit.started";
    public static final @NotNull String ADMIN_AUDIT_SUMMARY = "admin.audit.summary-notice";
    public static final @NotNull String ADMIN_AUDIT_NOTHING = "admin.audit.nothing-line";
    public static final @NotNull String ADMIN_AUDIT_SETTLED = "admin.audit.settled-notice";
    public static final @NotNull String ADMIN_AUDIT_REPORT = "admin.audit.report";
    public static final @NotNull String ADMIN_AUDIT_APPLYING = "admin.audit.applying-result";
    public static final @NotNull String ADMIN_AUDIT_APPLIED = "admin.audit.applied";
    public static final @NotNull String ADMIN_AUDIT_BUSY = "admin.audit.busy";
    public static final @NotNull String ADMIN_AUDIT_NOT_READY = "admin.audit.not-ready";
    public static final @NotNull String ADMIN_AUDIT_PLAYERS_ONLY = "admin.audit.players-only-result";
    public static final @NotNull String ADMIN_AUDIT_FAILED = "admin.audit.failed-result";
    public static final @NotNull String ADMIN_AUDIT_VOID_REASON = "admin.audit.void-reason";

    // admin: investigation
    public static final @NotNull String ADMIN_INV_STATUS_NO_PERMISSION = "admin.investigation.status-no-permission";
    public static final @NotNull String ADMIN_INV_STATUS_UPDATED = "admin.investigation.status-updated-result";
    public static final @NotNull String ADMIN_INV_DELETE_WARNING = "admin.investigation.delete-warning-notice";
    public static final @NotNull String ADMIN_INV_DELETE_CONFIRM_HINT = "admin.investigation.delete-confirm-prompt";
    public static final @NotNull String ADMIN_INV_DELETED = "admin.investigation.deleted-result";
    public static final @NotNull String ADMIN_INV_DELETE_ROWS_FAILED = "admin.investigation.delete-rows-failed-result";
    public static final @NotNull String ADMIN_INV_DELETE_RECORDS_PREVIEW = "admin.investigation.delete-records-preview-notice";
    public static final @NotNull String ADMIN_INV_DELETE_RECORDS_FINES = "admin.investigation.delete-records-fines-result";
    public static final @NotNull String ADMIN_INV_DELETE_KEPT_JAILING = "admin.investigation.delete-kept-jailing-notice";
    public static final @NotNull String ADMIN_INV_RECORDS_ERASED = "admin.investigation.records-erased-line";
    public static final @NotNull String ADMIN_INV_KEPT_JAILING_REASON_NOT_FOUND = "admin.investigation.kept-jailing-reason-not-found-result";
    public static final @NotNull String ADMIN_INV_RECORDS_ERASE_FAILED = "admin.investigation.records-erase-failed-result";
    public static final @NotNull String ADMIN_INV_PROGRESS_UPDATED = "admin.investigation.progress-updated-result";
    public static final @NotNull String ADMIN_INV_DETECTIVE_NOT_ON_CASE = "admin.investigation.detective-not-on-case";
    public static final @NotNull String ADMIN_INV_DETECTIVE_ALREADY_ON_CASE = "admin.investigation.detective-already-on-case";
    public static final @NotNull String ADMIN_INV_DETECTIVE_ADDED = "admin.investigation.detective-added-result";
    public static final @NotNull String ADMIN_INV_DETECTIVE_REMOVED = "admin.investigation.detective-removed-result";
    public static final @NotNull String ADMIN_INV_DETECTIVE_NONE_LEFT = "admin.investigation.detective-none-left";
    public static final @NotNull String ADMIN_INV_UNBRUSH_DONE = "admin.investigation.unbrush-done-result";
    public static final @NotNull String ADMIN_INV_UNBRUSH_NONE = "admin.investigation.unbrush-none-result";
    public static final @NotNull String ADMIN_INV_UNBRUSH_SEARCH_RUNNING = "admin.investigation.unbrush-search-running";
    public static final @NotNull String ADMIN_INV_UNBRUSH_SEARCH_WON = "admin.investigation.unbrush-search-won-result";
    public static final @NotNull String ADMIN_INV_UNBRUSH_FAILED = "admin.investigation.unbrush-failed-result";
    public static final @NotNull String ADMIN_CLUES_PLAYERS_ONLY = "admin.investigation.clues-players-only-result";
    public static final @NotNull String ADMIN_CLUES_NONE = "admin.investigation.clues-none";
    public static final @NotNull String ADMIN_CLUES_GIVEN = "admin.investigation.clues-given-line";

    // emergency
    public static final @NotNull String EMERGENCY_REJECT_OPEN = "emergency.reject-open";
    public static final @NotNull String EMERGENCY_REJECT_SEARCHED = "emergency.reject-searched";
    public static final @NotNull String EMERGENCY_REJECT_SOLVED = "emergency.reject-solved";
    public static final @NotNull String EMERGENCY_REJECT_COLD = "emergency.reject-cold-result";
    public static final @NotNull String EMERGENCY_REJECT_OTHER = "emergency.reject-other";
    public static final @NotNull String EMERGENCY_TARGETING_UNAVAILABLE = "emergency.targeting-unavailable-result";
    public static final @NotNull String EMERGENCY_SUBMIT_PLAYERS_ONLY = "emergency.submit-players-only-result";
    public static final @NotNull String EMERGENCY_SEND_NO_PERMISSION = "emergency.send-no-permission";
    public static final @NotNull String EMERGENCY_SUBMITTED = "emergency.submitted-result";
    public static final @NotNull String EMERGENCY_SUBMIT_FAILED = "emergency.submit-failed-result";
    public static final @NotNull String EMERGENCY_NO_CORPSE_TARGETED = "emergency.no-corpse-targeted-result";
    public static final @NotNull String EMERGENCY_SELF_REPORT_AVAILABLE = "emergency.self-report-available-result";
    public static final @NotNull String EMERGENCY_SELF_REPORT_EXPIRED = "emergency.self-report-expired-result";
    public static final @NotNull String EMERGENCY_MENU_PLAYERS_ONLY = "emergency.menu-players-only-result";
    public static final @NotNull String EMERGENCY_LIST_HEADER = "emergency.list-header";
    public static final @NotNull String EMERGENCY_LIST_ENTRY = "emergency.list-entry";
    public static final @NotNull String EMERGENCY_REPORT_HEADER = "emergency.report-header";
    public static final @NotNull String EMERGENCY_REPORT_CASE = "emergency.report-case";
    public static final @NotNull String EMERGENCY_REPORT_REPORTER = "emergency.report-reporter";
    public static final @NotNull String EMERGENCY_REPORT_CREATED = "emergency.report-created";
    public static final @NotNull String EMERGENCY_REPORT_NOT_FOUND = "emergency.report-not-found";
    public static final @NotNull String EMERGENCY_REPORT_AMBIGUOUS = "emergency.report-ambiguous-result";
    public static final @NotNull String EMERGENCY_REPORT_LOOKUP_FAILED = "emergency.report-lookup-failed-result";
    public static final @NotNull String EMERGENCY_NOT_READY = "emergency.not-ready";

    // record
    public static final @NotNull String RECORD_CONSOLE_NEEDS_PLAYER = "record.console-needs-player-result";
    public static final @NotNull String RECORD_NO_PERMISSION = "record.no-permission";
    public static final @NotNull String RECORD_POLICE_HEADER = "record.police-header";
    public static final @NotNull String RECORD_CRIMINAL_HEADER = "record.criminal-header";
    public static final @NotNull String RECORD_CREATED = "record.created";
    public static final @NotNull String RECORD_COMPLETED_INVESTIGATIONS = "record.completed-investigations";
    public static final @NotNull String RECORD_INVOLVED_INVESTIGATIONS = "record.involved-investigations";
    public static final @NotNull String RECORD_WANTED_LEVEL = "record.wanted-level";
    public static final @NotNull String RECORD_POLICE_LOAD_FAILED = "record.police-load-failed-result";
    public static final @NotNull String RECORD_CRIMINAL_LOAD_FAILED = "record.criminal-load-failed-result";
    public static final @NotNull String STATUS_PLAYERS_ONLY = "record.status-players-only-result";
    public static final @NotNull String RECORD_FILE_PLAYERS_ONLY = "record.file-players-only-result";

    // wanted
    public static final @NotNull String WANTED_PLAYERS_ONLY = "wanted.players-only-result";
    public static final @NotNull String WANTED_RECORDS_LOADING = "wanted.records-loading";
    public static final @NotNull String WANTED_LIST_NO_PERMISSION = "wanted.list-no-permission";
    public static final @NotNull String WANTED_CREATE_NO_PERMISSION = "wanted.create-no-permission";
    public static final @NotNull String WANTED_RESOLVE_FAILED = "wanted.resolve-failed-result";

    public static final @NotNull String STEPS_NOW_FOLLOWING = "steps.now-following";
    public static final @NotNull String STEPS_NOT_A_DETECTIVE = "steps.not-a-detective";

    // record

    // wanted
    public static final @NotNull String WANTED_ENTRY_SAVE_FAILED = "wanted.entry-save-failed-result";

    // jail
    public static final @NotNull String JAIL_NO_LONGER_CUFFED = "jail.no-longer-cuffed";
    public static final @NotNull String JAIL_CUFFED = "jail.cuffed-line";
    public static final @NotNull String JAIL_UNCUFFED = "jail.uncuffed";
    public static final @NotNull String JAIL_NO_TELEPORT_CUFFED = "jail.no-teleport-cuffed-result";
    public static final @NotNull String JAIL_NO_TELEPORT_PROCESSING = "jail.no-teleport-processing-result";

    // investigation
    public static final @NotNull String INVESTIGATION_GUIDED_TO_SCENE = "investigation.guided-to-scene";
    public static final @NotNull String INVESTIGATION_SCENE_GUIDANCE_UNAVAILABLE = "investigation.scene-guidance-unavailable";
    public static final @NotNull String INVESTIGATION_ALREADY_REPORTED = "investigation.already-reported-result";

    // steps
    public static final @NotNull String STEPS_NEXT_UNSEARCHED = "steps.next-unsearched";

    // minigame
    public static final @NotNull String MINIGAME_FORCE_WON = "minigame.force-won-result";
    public static final @NotNull String MINIGAME_FORCE_LOST = "minigame.force-lost-result";

    // search
    public static final @NotNull String SEARCH_ALREADY_SEARCHED = "search.already-searched";
    public static final @NotNull String SEARCH_NOT_DETECTIVE = "search.not-detective";
    public static final @NotNull String SEARCH_NO_PERMISSION = "search.no-permission";
    public static final @NotNull String SEARCH_NOT_SEARCHABLE_UNREPORTED = "search.not-searchable-unreported";
    public static final @NotNull String SEARCH_NOT_SEARCHABLE_UNCLAIMED = "search.not-searchable-unclaimed-result";
    public static final @NotNull String SEARCH_NOT_SEARCHABLE_SEARCHED = "search.not-searchable-searched";
    public static final @NotNull String SEARCH_NOT_SEARCHABLE_SOLVED = "search.not-searchable-solved";
    public static final @NotNull String SEARCH_NOT_SEARCHABLE_COLD = "search.not-searchable-cold";
    public static final @NotNull String SEARCH_NOT_SEARCHABLE_OTHER = "search.not-searchable-other";
    public static final @NotNull String SEARCH_CLUES_UNREACHABLE_GRANTED = "search.clues-unreachable-granted-line";

    // scanner
    public static final @NotNull String SCANNER_UNAVAILABLE = "scanner.unavailable-result";
    public static final @NotNull String WANTED_WORLD_BLACKLISTED = "wanted.world-blacklisted";
    public static final @NotNull String WANTED_WORLD_EJECTED = "wanted.world-ejected-result";
    public static final @NotNull String SCANNER_NOTHING_CARRIED = "scanner.nothing-carried";
    public static final @NotNull String SCANNER_RESULT_CASE_LINE = "scanner.result-case-notice";
    public static final @NotNull String SCANNER_REFUSED_CASE_CLOSED = "scanner.refused-case-closed-result";
    public static final @NotNull String SCANNER_REFUSED_NOT_DETECTIVE = "scanner.refused-not-detective-result";
    public static final @NotNull String SCANNER_REFUSED_UNKNOWN = "scanner.refused-unknown-result";

    // processing
    public static final @NotNull String PROCESSING_RECORD_LOAD_FAILED_FOR = "processing.record-load-failed-for";
    public static final @NotNull String PROCESSING_QUIT_IN_CUSTODY = "processing.quit-in-custody";
    public static final @NotNull String PROCESSING_NOT_WANTED = "processing.not-wanted";
    public static final @NotNull String PROCESSING_PLAYERS_ONLY = "processing.players-only-result";
    public static final @NotNull String PROCESSING_GUIDE_OFF = "processing.guide-off";
    public static final @NotNull String PROCESSING_GUIDE_NOT_RUNNING = "processing.guide-not-running";
    public static final @NotNull String PROCESSING_NO_ROOMS = "processing.no-rooms";


    // killlimit
    public static final @NotNull String KILL_LIMIT_PAIR_REACHED = "killlimit.pair-reached-result";
    public static final @NotNull String KILL_LIMIT_TOTAL_REACHED = "killlimit.total-reached-result";
    public static final @NotNull String KILL_LIMIT_PAIR_BLOCKED = "killlimit.pair-blocked-result";
    public static final @NotNull String KILL_LIMIT_TOTAL_BLOCKED = "killlimit.total-blocked-result";

    // replay
    public static final @NotNull String REPLAY_PREPARING = "replay.preparing-result";
    public static final @NotNull String REPLAY_STARTED = "replay.started-result";
    public static final @NotNull String REPLAY_JOINED = "replay.joined";
    public static final @NotNull String REPLAY_NOT_ALLOWED = "replay.not-allowed";
    public static final @NotNull String REPLAY_LEFT = "replay.left";
    public static final @NotNull String REPLAY_FINISHED = "replay.finished";
    public static final @NotNull String REPLAY_PAUSED = "replay.paused";
    public static final @NotNull String REPLAY_RESUMED = "replay.resumed";
    public static final @NotNull String REPLAY_REVERSED = "replay.reversed";
    public static final @NotNull String REPLAY_SPEED_SET = "replay.speed-set";
    public static final @NotNull String REPLAY_NOT_VIEWING = "replay.not-viewing";
    public static final @NotNull String REPLAY_ALREADY_VIEWING = "replay.already-viewing";
    public static final @NotNull String REPLAY_NOTHING_TO_REPLAY = "replay.nothing-to-replay";
    public static final @NotNull String REPLAY_UNSUPPORTED_TYPE = "replay.unsupported-type";
    public static final @NotNull String REPLAY_NO_TELEPORT = "replay.no-teleport";
    public static final @NotNull String REPLAY_RESTORED = "replay.restored";
    public static final @NotNull String REPLAY_FAILED = "replay.failed";
    public static final @NotNull String REPLAY_PAUSES_ON = "replay.pauses-on";
    public static final @NotNull String REPLAY_PAUSES_OFF = "replay.pauses-off";
    public static final @NotNull String REPLAY_RELOADED = "replay.reloaded";
    public static final @NotNull String REPLAY_CAMERA_SEATED = "replay.camera-seated";
    public static final @NotNull String REPLAY_CAMERA_UNAVAILABLE = "replay.camera-unavailable";
    public static final @NotNull String REPLAY_CAMERA_FREECAM = "replay.camera-freecam-result";
    public static final @NotNull String REPLAY_CAMERA_LOCKED = "replay.camera-locked";
    public static final @NotNull String REPLAY_CAMERA_SPECTATING = "replay.camera-spectating";
    public static final @NotNull String REPLAY_CAMERA_SPECTATE_ENDED = "replay.camera-spectate-ended";
    public static final @NotNull String REPLAY_CAMERA_NOT_SEATED = "replay.camera-not-seated";
    public static final @NotNull String REPLAY_CAMERA_UNKNOWN_ACTOR = "replay.camera-unknown-actor-result";
    public static final @NotNull String REPLAY_CAMERA_ACTOR_OFF_STAGE = "replay.camera-actor-off-stage";
    public static final @NotNull String REPLAY_SETTINGS_ADJUSTING = "replay.settings-adjusting";

    // performance
    public static final @NotNull String PERFORMANCE_ON = "performance.on";
    public static final @NotNull String PERFORMANCE_OFF = "performance.off";
    public static final @NotNull String PERFORMANCE_PLAYERS_ONLY = "performance.players-only-result";

    // consent
    public static final @NotNull String CONSENT_ON = "consent.on-result";
    public static final @NotNull String CONSENT_OFF = "consent.off-result";
    public static final @NotNull String CONSENT_STATUS_ON = "consent.status-on-result";
    public static final @NotNull String CONSENT_STATUS_OFF = "consent.status-off-result";
    public static final @NotNull String CONSENT_STATUS_ON_OTHER = "consent.status-on-other-result";
    public static final @NotNull String CONSENT_STATUS_OFF_OTHER = "consent.status-off-other-result";
    public static final @NotNull String CONSENT_TARGET_OFFLINE = "consent.target-offline";
    public static final @NotNull String CONSENT_IN_COMBAT = "consent.in-combat";
    public static final @NotNull String CONSENT_PLAYERS_ONLY = "consent.players-only-result";

    // settings
    public static final @NotNull String SETTINGS_PLAYERS_ONLY = "settings.players-only-result";

    // fight
    public static final @NotNull String FIGHT_ATTACKER_STARTED = "fight.attacker-started";
    public static final @NotNull String FIGHT_ATTACKER_STARTED_SHOT = "fight.attacker-started-shot-line";
    public static final @NotNull String FIGHT_ATTACKER_STARTED_UNARMED = "fight.attacker-started-unarmed";
    public static final @NotNull String FIGHT_STARTED_VICTIM = "fight.started-victim-result";
    public static final @NotNull String FIGHT_STARTED_VICTIM_SHOT = "fight.started-victim-shot-notice";
    public static final @NotNull String FIGHT_STARTED_VICTIM_UNARMED = "fight.started-victim-unarmed-result";
    public static final @NotNull String FIGHT_STARTED_ATTACKER_PET = "fight.started-attacker-pet";
    public static final @NotNull String FIGHT_STARTED_VICTIM_PET = "fight.started-victim-pet";
    public static final @NotNull String FIGHT_STARTED_ATTACKER_EXPLOSIVE = "fight.started-attacker-explosive";
    public static final @NotNull String FIGHT_STARTED_VICTIM_EXPLOSIVE = "fight.started-victim-explosive-result";
    public static final @NotNull String FIGHT_STARTED_ATTACKER_INDIRECT = "fight.started-attacker-indirect";
    public static final @NotNull String FIGHT_STARTED_VICTIM_INDIRECT = "fight.started-victim-indirect";
    public static final @NotNull String FIGHT_STARTED_VICTIM_NO_PROMISE = "fight.started-victim-no-promise";
    public static final @NotNull String FIGHT_PET_LABEL = "fight.pet-label";
    public static final @NotNull String FIGHT_BAR_LINE = "fight.bar-line";
    public static final @NotNull String FIGHT_OVER_LINE = "fight.over-line";
    public static final @NotNull String FIGHT_OVER_FLASH_LINE = "fight.over-flash-line";
    public static final @NotNull String FIGHT_DEFEND_OTHERS = "fight.defend-others-result";
    public static final @NotNull String FIGHT_STEPPED_IN = "fight.stepped-in-line";
    public static final @NotNull String FIGHT_STEPPED_IN_AGAINST = "fight.stepped-in-against-notice";
    public static final @NotNull String FIGHT_STEP_IN_BAR = "fight.step-in-bar-line";
    public static final @NotNull String FIGHT_STEP_IN_GRACE_BAR = "fight.step-in-grace-bar-line";
    public static final @NotNull String FIGHT_STEP_IN_OVER_LINE = "fight.step-in-over-line";
    public static final @NotNull String FIGHT_STEP_IN_OVER_FLASH_LINE = "fight.step-in-over-flash-line";
    public static final @NotNull String FIGHT_OVER_AFTER_DEATH_LINE = "fight.over-after-death-notice";
    public static final @NotNull String FIGHT_OVER_ON_RESPAWN_LINE = "fight.over-on-respawn-line";

    // duel
    public static final @NotNull String DUEL_CHALLENGE_SENT = "duel.challenge-sent";
    public static final @NotNull String DUEL_CHALLENGE_RECEIVED = "duel.challenge-received-result";
    public static final @NotNull String DUEL_VIEW_BUTTON = "duel.view-button";
    public static final @NotNull String DUEL_ACCEPT_BUTTON = "duel.accept-button";
    public static final @NotNull String DUEL_DECLINE_BUTTON = "duel.decline-button";
    public static final @NotNull String DUEL_STARTED = "duel.started-result";
    public static final @NotNull String DUEL_DECLINED = "duel.declined";
    public static final @NotNull String DUEL_DECLINED_BY = "duel.declined-by";
    public static final @NotNull String DUEL_ENDING_SOON = "duel.ending-soon-result";
    public static final @NotNull String DUEL_ENDED_TIME = "duel.ended-time-result";
    public static final @NotNull String DUEL_ENDED_DEATH = "duel.ended-death-result";
    public static final @NotNull String DUEL_ENDED_DIED = "duel.ended-died-result";
    public static final @NotNull String DUEL_INTERRUPTED = "duel.interrupted-result";
    public static final @NotNull String DUEL_INTERRUPTED_OUTSIDER = "duel.interrupted-outsider-result";
    public static final @NotNull String DUEL_BAR_LINE = "duel.bar-line";
    public static final @NotNull String DUEL_OVER_LINE = "duel.over-line";
    public static final @NotNull String DUEL_OVER_FLASH_LINE = "duel.over-flash-line";
    public static final @NotNull String DUEL_INTERRUPTED_BAR = "duel.interrupted-bar";
    public static final @NotNull String DUEL_INTERRUPTED_BAR_FLASH = "duel.interrupted-bar-flash";
    public static final @NotNull String DUEL_ENDED_BY = "duel.ended-by-result";
    public static final @NotNull String DUEL_ENDED_BY_YOU = "duel.ended-by-you-result";
    public static final @NotNull String DUEL_ENDED_QUIT = "duel.ended-quit";
    public static final @NotNull String DUEL_NO_CHALLENGE = "duel.no-challenge";
    public static final @NotNull String DUEL_TARGET_OFFLINE = "duel.target-offline";
    public static final @NotNull String DUEL_SELF = "duel.self";
    public static final @NotNull String DUEL_ALREADY_DUELLING = "duel.already-duelling";
    public static final @NotNull String DUEL_TARGET_DUELLING = "duel.target-duelling";
    public static final @NotNull String DUEL_IN_COMBAT = "duel.in-combat";
    public static final @NotNull String DUEL_TARGET_IN_COMBAT = "duel.target-in-combat";
    public static final @NotNull String DUEL_NOT_DUELLING = "duel.not-duelling";
    public static final @NotNull String DUEL_PLAYERS_ONLY = "duel.players-only-result";

    // tracking
    public static final @NotNull String TRACKING_STOPPED = "tracking.stopped";
    public static final @NotNull String TRACKING_NOT_RUNNING = "tracking.not-running";
    public static final @NotNull String TRACKING_TARGET_OFFLINE = "tracking.target-offline-result";
    public static final @NotNull String TRACKING_TARGET_BACK = "tracking.target-back";
    public static final @NotNull String TRACKING_SWITCHED_OFF = "tracking.switched-off-notice";
    public static final @NotNull String TRACKING_NO_LONGER_OFFICER = "tracking.no-longer-officer-notice";


    // admin.jail
    public static final @NotNull String ADMIN_JAIL_PLAYERS_ONLY = "admin.jail.players-only-result";
    public static final @NotNull String ADMIN_JAIL_TARGET_OFFLINE = "admin.jail.target-offline-result";
    public static final @NotNull String ADMIN_JAIL_USE_SENTENCE = "admin.jail.use-sentence-result";
    public static final @NotNull String ADMIN_JAIL_NO_REGIONS = "admin.jail.no-regions";

    // admin.release
    public static final @NotNull String ADMIN_RELEASE_NOT_SERVING = "admin.release.not-serving";
    public static final @NotNull String ADMIN_RELEASE_RELEASED = "admin.release.released-result";
    public static final @NotNull String ADMIN_RELEASE_FAILED = "admin.release.failed-result";

    // debt
    public static final @NotNull String DEBT_LEVIED_PAID = "debt.levied-paid";
    public static final @NotNull String DEBT_LEVIED_OWING = "debt.levied-owing-result";
    public static final @NotNull String DEBT_COLLECTED = "debt.collected";
    public static final @NotNull String DEBT_COLLECTED_CLEARED = "debt.collected-cleared-result";
    public static final @NotNull String DEBT_REFUNDED = "debt.refunded-result";
    public static final @NotNull String DEBT_NONE = "debt.none";
    public static final @NotNull String DEBT_NONE_OTHER = "debt.none-other";
    public static final @NotNull String DEBT_LIST_HEADER_OTHER = "debt.list-header-other";
    public static final @NotNull String DEBT_LIST_LINE = "debt.list-line";
    public static final @NotNull String DEBT_UNNAMED_GOVERNMENT = "debt.unnamed-government";
    public static final @NotNull String DEBT_NO_REASON = "debt.no-reason";
    public static final @NotNull String DEBT_PAY_NOTHING_TAKEN = "debt.pay-nothing-taken";
    public static final @NotNull String DEBT_LOADING = "debt.loading";
    public static final @NotNull String DEBT_UNAVAILABLE = "debt.unavailable-result";
    public static final @NotNull String DEBT_PLAYERS_ONLY = "debt.players-only-result";
    public static final @NotNull String DEBT_OTHERS_NO_PERMISSION = "debt.others-no-permission";
    public static final @NotNull String DEBT_OWN_NO_PERMISSION = "debt.own-no-permission";
    public static final @NotNull String DEBT_FORGIVEN = "debt.forgiven";

    // voided
    public static final @NotNull String VOIDED_FAILED = "voided.failed-result";
    public static final @NotNull String VOIDED_RECORDS_NOT_CLEARED = "voided.records-not-cleared-result";
    public static final @NotNull String VOIDED_REFUSAL_REASON_BLANK = "voided.refusal.reason-blank";
    public static final @NotNull String VOIDED_REFUSAL_CASE_NOT_LOADED = "voided.refusal.case-not-loaded";
    public static final @NotNull String VOIDED_REFUSAL_ALREADY_VOIDED = "voided.refusal.already-voided";
    public static final @NotNull String VOIDED_REFUSAL_NOTHING_TO_TAKE_OFF = "voided.refusal.nothing-to-take-off";
    public static final @NotNull String VOIDED_REFUSAL_IN_PROGRESS = "voided.refusal.in-progress";
    public static final @NotNull String VOIDED_REFUSAL_NOT_VOIDED = "voided.refusal.not-voided";
    public static final @NotNull String VOIDED_REFUSAL_RECORDS_ALREADY_CLEARED = "voided.refusal.records-already-cleared";
    public static final @NotNull String VOIDED_REFUSAL_RECORDS_NOT_CLEARED = "voided.refusal.records-not-cleared";
    public static final @NotNull String VOIDED_REFUSAL_ALREADY_UPHELD = "voided.refusal.already-upheld";
    public static final @NotNull String VOIDED_REFUSAL_NOT_A_CASE_VOID = "voided.refusal.not-a-case-void";
    public static final @NotNull String VOIDED_REFUSAL_CASE_ROWS_GONE = "voided.refusal.case-rows-gone-result";
    public static final @NotNull String VOIDED_PLAYERS_ONLY = "voided.players-only-result";

    // shown when a game-config template for the same line is blank or not loaded yet
    public static final @NotNull String BAIL_UNAVAILABLE = "bail.unavailable-result";
    public static final @NotNull String BAIL_NO_SENTENCE = "bail.no-sentence";
    public static final @NotNull String TOOL_CUFFED_CANNOT_FIGHT = "tool.cuffed-cannot-fight-result";
    public static final @NotNull String TOOL_CUFF_ESCAPE_COOLDOWN = "tool.cuff-escape-cooldown";
    public static final @NotNull String TOOL_CUFF_ESCAPE_FAILED = "tool.cuff-escape-failed";
    public static final @NotNull String TOOL_CUFF_ESCAPE_SUCCEEDED = "tool.cuff-escape-succeeded";
    public static final @NotNull String TOOL_CUFF_ESCAPE_OFFICER_ALERT = "tool.cuff-escape-officer-alert";
    public static final @NotNull String HELP_NO_COMMANDS = "help.no-commands";
    public static final @NotNull String HELP_HEADER = "help.header-result";
    public static final @NotNull String HELP_LINE = "help.line";
    public static final @NotNull String SENTENCE_NOT_SERVING = "sentence.not-serving-result";

    // /hs admin config
    public static final @NotNull String ADMIN_CONFIG_MISSING = "admin.config.missing";
    public static final @NotNull String ADMIN_CONFIG_MISSING_HOVER = "admin.config.missing-hover";
    public static final @NotNull String ADMIN_CONFIG_LIST_SIZE = "admin.config.list-size-line";
    public static final @NotNull String ADMIN_CONFIG_LIST_MORE = "admin.config.list-more";
    public static final @NotNull String ADMIN_CONFIG_PARSED_LABEL = "admin.config.parsed-label";

    // a case argument that names no case the sender may use
    public static final @NotNull String INVESTIGATION_NO_MATCH = "investigation.no-match-result";

    // an argument a command could not read
    public static final @NotNull String COMMON_UNKNOWN_OPTION = "common.unknown-option-result";
    public static final @NotNull String COMMON_BAD_DURATION = "common.bad-duration-result";
}
