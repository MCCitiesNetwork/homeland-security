package com.minecraftcitiesnetwork.homelandsecurity.record.file;

import com.minecraftcitiesnetwork.homelandsecurity.presence.Visibility;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.Investigation;
import com.minecraftcitiesnetwork.homelandsecurity.api.investigation.InvestigationManager;
import com.minecraftcitiesnetwork.homelandsecurity.api.permission.HomelandSecurityPermission;
import com.minecraftcitiesnetwork.homelandsecurity.api.profile.PlayerNames;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.CriminalRecord;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.WantedLevelHistoryEntryDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.PoliceFlagType;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.Region;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogStyle;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenText;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.Breadcrumb;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ButtonRole;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ConfirmScreen.Outcome;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuButton;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuDialogs;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.StatusLine;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.MenuNavigator;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.NavigableMenu;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.Opening;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.Pending;
import com.minecraftcitiesnetwork.homelandsecurity.fine.Cents;
import com.minecraftcitiesnetwork.homelandsecurity.fine.FineDebts;
import com.minecraftcitiesnetwork.homelandsecurity.fine.OutstandingDebtsMenu;
import com.minecraftcitiesnetwork.homelandsecurity.fine.PlayerDebtsMenu;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.CaseRole;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.board.CaseFind;
import com.minecraftcitiesnetwork.homelandsecurity.jail.JailHistoryMenu;
import com.minecraftcitiesnetwork.homelandsecurity.jail.JailListMenu;
import com.minecraftcitiesnetwork.homelandsecurity.jail.WantedChargeLedger;
import com.minecraftcitiesnetwork.homelandsecurity.killlimit.KillCounts;
import com.minecraftcitiesnetwork.homelandsecurity.killlimit.KillLimitSettings;
import com.minecraftcitiesnetwork.homelandsecurity.record.CriminalRecordMenu;
import com.minecraftcitiesnetwork.homelandsecurity.record.CriminalRecordPlaceholders;
import com.minecraftcitiesnetwork.homelandsecurity.record.RecordHost;
import com.minecraftcitiesnetwork.homelandsecurity.record.file.PlayerFileActions.Action;
import com.minecraftcitiesnetwork.homelandsecurity.record.wanted.WantedCreateMenu;
import com.minecraftcitiesnetwork.homelandsecurity.record.wanted.WantedLevelHistoryMenu;
import com.minecraftcitiesnetwork.homelandsecurity.util.DurationUtil;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * The player file: one screen for staff about one player. It shows the player's record, opens their
 * cases, wanted points, jailings and debts, and offers the staff actions the viewer may use. Each
 * action has its own confirmation or form, and calls what its command calls.
 * <p>
 * Everything the file shows is read again each time it is built, so a result lands on a file that
 * shows it.
 */
public class PlayerFileMenu implements NavigableMenu {

    /** Who may see a player file: this screen, its Cases, Look Up, Home and {@code /hs player}. */
    public static final @NotNull HomelandSecurityPermission PERMISSION = HomelandSecurityPermission.RECORD_CRIMINAL_OTHER;

    private final @NotNull RecordHost plugin;
    private final @NotNull Player viewer;
    private final @NotNull CriminalRecord criminalRecord;
    private final @NotNull String playerName;

    private PlayerFileMenu(
            @NotNull RecordHost plugin,
            @NotNull Player viewer,
            @NotNull CriminalRecord criminalRecord,
            @NotNull String playerName) {
        this.plugin = plugin;
        this.viewer = viewer;
        this.criminalRecord = criminalRecord;
        this.playerName = playerName;
    }

    /**
     * The player's file, once their record is loaded: what {@link #open} shows, and a landing's stand-in.
     * Loading the record creates and saves one for a player who has none, so a viewer who may not see
     * the file is turned away before anything is read.
     */
    public static @NotNull Pending<?> load(@NotNull Player viewer, @NotNull RecordHost plugin,
                                           @NotNull UUID playerId, @NotNull String playerName) {
        if (!mayOpen(viewer)) {
            return new Pending<>(CompletableFuture.completedFuture(playerId), _ -> Opening.notPermitted());
        }
        return new Pending<>(plugin.playerRecordManager().getOrCreateCriminalRecord(playerId),
                record -> Opening.screen(new PlayerFileMenu(plugin, viewer, record, playerName)));
    }

    /** Whether {@code menu} is the file of {@code playerId}, for a landing that looks for it on the trail. */
    public static boolean isFileOf(@NotNull NavigableMenu menu, @NotNull UUID playerId) {
        return menu instanceof PlayerFileMenu file && file.criminalRecord.ownerUniqueIdentifier().equals(playerId);
    }

    /** Loads the player's record, then opens their file where {@code placement} says. Main thread. */
    public static void open(@NotNull Player viewer, @NotNull RecordHost plugin, @NotNull UUID playerId,
                            @NotNull String playerName, @NotNull MenuNavigator.Placement placement) {
        MenuNavigator.show(plugin, viewer, placement, load(viewer, plugin, playerId, playerName));
    }

    /** Opens the file of a record already loaded, where {@code placement} says. Main thread. */
    public static void open(@NotNull Player viewer, @NotNull RecordHost plugin,
                            @NotNull CriminalRecord criminalRecord, @NotNull String playerName,
                            @NotNull MenuNavigator.Placement placement) {
        MenuNavigator.show(plugin, viewer, placement,
                Pending.now(new PlayerFileMenu(plugin, viewer, criminalRecord, playerName)));
    }

    /**
     * Where a staff action from the file lands when what it needs has not loaded yet: on the file,
     * under the style's not-ready line.
     */
    static @NotNull Outcome notReady(@NotNull RecordHost plugin) {
        return Outcome.error(plugin.dialogStyle().notReadyStatus(), PlayerFileMenu.class);
    }

    /** Whether {@code viewer} may see a player file, and the file's Cases: {@link #PERMISSION}. */
    public static boolean mayOpen(@NotNull Player viewer) {
        return PERMISSION.has(viewer);
    }

    /**
     * Whether {@code viewer} reads {@code owner} through the player file rather than a record: staff
     * get the file for anybody else, since it holds both records' cases. Their own record, and
     * everybody's for a viewer without the file, stays the record.
     */
    public static boolean opensFileOf(@NotNull Player viewer, @NotNull UUID owner) {
        return !viewer.getUniqueId().equals(owner) && mayOpen(viewer);
    }

    /** The file of {@code record}'s owner where {@link #opensFileOf} says, and their criminal record otherwise. */
    public static @NotNull NavigableMenu fileOrRecord(@NotNull Player viewer, @NotNull RecordHost plugin,
                                               @NotNull CriminalRecord record, @NotNull String playerName) {
        return opensFileOf(viewer, record.ownerUniqueIdentifier())
                ? new PlayerFileMenu(plugin, viewer, record, playerName)
                : CriminalRecordMenu.create(viewer, plugin, record, playerName);
    }

    @Override
    public boolean permitted(@NotNull Player player) {
        return mayOpen(player);
    }

    /** The time left on the player's sentence, or zero when they have none or the jail has not loaded. */
    static long remainingMs(@NotNull RecordHost plugin, @NotNull UUID playerId) {
        return plugin.findJailingManager().map(jailing -> jailing.getRemainingSentenceMs(playerId).orElse(0L)).orElse(0L);
    }

    /** The title, bound with the name only: the screens under this one read it for their Back button. */
    @Override
    public @NotNull Component subject() {
        return new ScreenText<>(plugin.playerFileMenuConfig(), Map.of("%player_name%", playerName)).title();
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return new PlayerFileMenu(plugin, viewer, criminalRecord, playerName);
    }

    /** The file's text, worked out from the record, the jail and the debts as they stand now. */
    private @NotNull ScreenText<PlayerFileMenuSettings> text() {
        List<WantedLevelHistoryEntryDto> outstanding = WantedChargeLedger.outstandingEntries(criminalRecord);
        int outstandingPoints = 0;
        for (WantedLevelHistoryEntryDto entry : outstanding) {
            outstandingPoints += entry.newWantedLevel() - entry.previousWantedLevel();
        }
        UUID playerId = criminalRecord.ownerUniqueIdentifier();

        Map<String, String> placeholders = new HashMap<>();
        placeholders.put("%player_name%", playerName);
        placeholders.put("%wanted_level%", String.valueOf(criminalRecord.wantedLevel()));
        placeholders.put("%outstanding_points%", String.valueOf(outstandingPoints));
        placeholders.put("%remaining%", DurationUtil.format(remainingMs(plugin, playerId)));
        placeholders.put("%debt%", Cents.format(plugin.payoutService(), CriminalRecordPlaceholders.owedBy(plugin, playerId)));
        return new ScreenText<>(plugin.playerFileMenuConfig(), placeholders);
    }

    @Override
    public @NotNull Dialog render(@NotNull StatusLine status) {
        DialogStyle current = plugin.dialogStyle();
        ScreenText<PlayerFileMenuSettings> text = text();
        PlayerFileMenuSettings settings = text.settings();
        UUID playerId = criminalRecord.ownerUniqueIdentifier();
        PlayerFileActions.Target target = target(viewer);
        Optional<List<CaseFind.Entry<Investigation<?, ?>>>> cases = plugin.findInvestigationManager()
                .map(manager -> CaseFind.involving(manager, playerId));

        List<DialogBody> body = new ArrayList<>();
        body.add(MenuDialogs.text(current, text.text(settings.wantedMiniMessage())));
        body.add(MenuDialogs.text(current, text.text(jailLine(settings, target))));
        body.add(MenuDialogs.text(current, text.text(settings.unpaidDebtMiniMessage())));
        if (cases.isPresent()) {
            List<CaseFind.Entry<Investigation<?, ?>>> involved = cases.orElseThrow();
            body.add(MenuDialogs.text(current, text.text(settings.casesMiniMessage(), Map.of(
                    "%suspect_count%", String.valueOf(PlayerFileCases.count(involved, CaseRole.SUSPECT)),
                    "%victim_count%", String.valueOf(PlayerFileCases.count(involved, CaseRole.VICTIM)),
                    "%detective_count%", String.valueOf(PlayerFileCases.count(involved, CaseRole.DETECTIVE))))));
        }
        for (Component line : killLines(text)) {
            body.add(MenuDialogs.text(current, line));
        }

        List<MenuButton> buttons = new ArrayList<>();
        buttons.add(cases.isEmpty() || !mayOpen(viewer) ? MenuButton.none() : MenuDialogs.button(current, ButtonRole.OPEN,
                text.text(settings.casesLabel(), Map.of("%count%", String.valueOf(cases.orElseThrow().size()))),
                (player, _) -> openCases(player)));
        buttons.add(MenuDialogs.button(current, ButtonRole.OPEN, text.text(settings.wantedPointsLabel()),
                (player, _) -> WantedLevelHistoryMenu.open(player, plugin, criminalRecord, playerName,
                        MenuNavigator.Placement.ON_TOP)));
        buttons.add(MenuDialogs.button(current, ButtonRole.OPEN, text.text(settings.jailHistoryLabel()),
                (player, _) -> JailHistoryMenu.open(player, plugin.jailHost(), criminalRecord, playerName,
                        MenuNavigator.Placement.ON_TOP)));
        buttons.add(debtsButton(current, text));
        PlayerFileActions.shown(viewer::hasPermission, target).stream()
                .filter(action -> trackingOffers(viewer, action))
                .map(action -> actionButton(current, text, action))
                .forEach(buttons::add);

        return MenuDialogs.screen(
                this,
                current,
                Breadcrumb.title(current, text.area(), text.title()),
                status,
                body,
                List.of(),
                buttons,
                MenuDialogs.backExit(current, viewer));
    }

    /** What the file knows about the player, as the viewer sees it now. */
    private @NotNull PlayerFileActions.Target target(@NotNull Player asking) {
        UUID playerId = criminalRecord.ownerUniqueIdentifier();
        Optional<Player> online = Visibility.of(plugin.plugin().getServer()).find(asking, playerId);
        boolean fugitive = online.isPresent() && plugin.findJailingManager()
                .map(jailing -> jailing.fugitiveManager().isFugitive(online.get())).orElse(false);
        return new PlayerFileActions.Target(
                asking.getUniqueId().equals(playerId),
                online.isPresent(),
                remainingMs(plugin, playerId) > 0L,
                fugitive,
                criminalRecord.wantedLevel() > 0,
                CriminalRecordPlaceholders.owedBy(plugin, playerId) > 0L);
    }

    private @NotNull String jailLine(@NotNull PlayerFileMenuSettings settings, @NotNull PlayerFileActions.Target target) {
        if (target.fugitive()) {
            return settings.jailFugitiveMiniMessage();
        }
        return target.serving() ? settings.jailServingMiniMessage() : settings.jailFreeMiniMessage();
    }

    /**
     * The kill limit lines, from {@code kill-limit-config.yml}: the total, then one line per victim
     * with the most kills first. A limit switched off has no line.
     */
    private @NotNull List<Component> killLines(@NotNull ScreenText<PlayerFileMenuSettings> text) {
        Optional<KillLimitSettings> limitsFound = plugin.findKillLimitConfig();
        Optional<KillCounts> countsFound = plugin.findKillLimitManager()
                .map(manager -> manager.killsOf(criminalRecord.ownerUniqueIdentifier()));
        if (limitsFound.isEmpty() || countsFound.isEmpty()) {
            return List.of();
        }
        KillLimitSettings limits = limitsFound.orElseThrow();
        KillCounts counts = countsFound.orElseThrow();
        PlayerFileMenuSettings settings = text.settings();

        List<Component> lines = new ArrayList<>();
        if (limits.totalKillLimit() > 0) {
            lines.add(text.text(settings.killsTotalMiniMessage(), Map.of(
                    "%kills%", String.valueOf(counts.total()),
                    "%limit%", String.valueOf(limits.totalKillLimit()),
                    "%decay%", DurationUtil.format(limits.totalDecayMillis()))));
        }
        if (limits.perVictimKillLimit() > 0) {
            String decay = DurationUtil.format(limits.perVictimDecayMillis());
            String limit = String.valueOf(limits.perVictimKillLimit());
            counts.perVictim().entrySet().stream()
                    .map(entry -> Map.entry(PlayerNames.displayName(entry.getKey()), entry.getValue()))
                    .sorted(Map.Entry.<String, Integer>comparingByValue(Comparator.reverseOrder())
                            .thenComparing(Map.Entry.comparingByKey()))
                    .forEach(entry -> lines.add(text.text(settings.killsVictimLine(), Map.of(
                            "%victim%", entry.getKey(),
                            "%kills%", String.valueOf(entry.getValue()),
                            "%limit%", limit,
                            "%decay%", decay))));
        }
        return lines;
    }

    /** Debts, for a viewer who may see other players' debts once the debts have loaded. */
    private @NotNull MenuButton debtsButton(@NotNull DialogStyle style, @NotNull ScreenText<PlayerFileMenuSettings> text) {
        Optional<FineDebts> debtsFound = plugin.findFineDebts();
        if (debtsFound.isEmpty() || !OutstandingDebtsMenu.PERMISSION.has(viewer)) {
            return MenuButton.none();
        }
        FineDebts debts = debtsFound.orElseThrow();
        UUID playerId = criminalRecord.ownerUniqueIdentifier();
        return MenuDialogs.button(style, ButtonRole.OPEN, text.text(text.settings().debtsLabel(),
                        Map.of("%count%", String.valueOf(debts.outstandingDebts(playerId).size()))),
                (player, _) -> openDebts(player));
    }

    private @NotNull MenuButton actionButton(@NotNull DialogStyle style, @NotNull ScreenText<PlayerFileMenuSettings> text,
                                             @NotNull Action action) {
        PlayerFileMenuSettings settings = text.settings();
        UUID playerId = criminalRecord.ownerUniqueIdentifier();
        ButtonRole role = switch (action) {
            case FILE_CHARGES, SEND_TO_JAIL, ADJUST_SENTENCE -> ButtonRole.OPEN;
            case TRACK -> ButtonRole.ACTION;
            case CLEAR_WANTED_POINTS, FORGIVE_ALL, RELEASE -> ButtonRole.IRREVERSIBLE;
        };
        String label = switch (action) {
            case FILE_CHARGES -> settings.fileChargesLabel();
            case SEND_TO_JAIL -> settings.sendToJailLabel();
            case TRACK -> PlayerActionConfirmMenu.trackKind(plugin, viewer, playerId) == PlayerActionConfirmMenu.Kind.STOP_TRACK
                    ? settings.stopTrackLabel() : settings.trackLabel();
            case CLEAR_WANTED_POINTS -> settings.clearWantedLabel();
            case FORGIVE_ALL -> settings.forgiveLabel();
            case ADJUST_SENTENCE -> settings.adjustSentenceLabel();
            case RELEASE -> settings.releaseLabel();
        };
        return MenuDialogs.button(style, role, text.text(label), viewer,
                player -> PlayerFileActions.permitted(action, player::hasPermission),
                (player, _) -> startAction(player, action));
    }

    /** The cases screen and the debts screen below ask for their own nodes. */
    private void openCases(@NotNull Player player) {
        Optional<InvestigationManager> casesFound = plugin.findInvestigationManager();
        if (casesFound.isEmpty()) {
            refuse(player, plugin.dialogStyle().notReadyStatus());
            return;
        }
        InvestigationManager cases = casesFound.orElseThrow();
        PlayerFileCasesMenu.open(player, plugin, cases, criminalRecord.ownerUniqueIdentifier(), playerName);
    }

    private void openDebts(@NotNull Player player) {
        Optional<FineDebts> debtsFound = plugin.findFineDebts();
        if (debtsFound.isEmpty()) {
            refuse(player, plugin.dialogStyle().notReadyStatus());
            return;
        }
        FineDebts debts = debtsFound.orElseThrow();
        PlayerDebtsMenu.open(player, plugin.fineHost(), debts, criminalRecord.ownerUniqueIdentifier(), playerName);
    }

    /**
     * Whether a Track button has a track to start or stop: false for Track when tracking is switched
     * off in the file or the player is offline, and the viewer has no track of theirs to stop. The
     * file's own {@code applies} already drops Track for an offline player, so only the file's
     * switch is new here; both are asked so neither is moved without the other. Every other action
     * is not tracking's to say.
     */
    private boolean trackingOffers(@NotNull Player player, @NotNull Action action) {
        return action != Action.TRACK
                || PlayerActionConfirmMenu.offersTrack(plugin, player, criminalRecord.ownerUniqueIdentifier());
    }

    /**
     * Opens what an action leads to. Whether the action still applies is asked again, since it can
     * change while the file sits open; the button asks for the action's permission.
     */
    private void startAction(@NotNull Player player, @NotNull Action action) {
        ScreenText<PlayerFileMenuSettings> text = text();
        if (!PlayerFileActions.applies(action, target(player)) || !trackingOffers(player, action)) {
            refuse(player, text.text(text.settings().noLongerAppliesStatus()));
            return;
        }
        UUID playerId = criminalRecord.ownerUniqueIdentifier();
        switch (action) {
            case FILE_CHARGES -> WantedCreateMenu.open(player, plugin, playerId, playerName, MenuNavigator.Placement.ON_TOP);
            case SEND_TO_JAIL -> sendToJail(player, playerId);
            case TRACK -> PlayerActionConfirmMenu.open(player, plugin, criminalRecord, playerName,
                    PlayerActionConfirmMenu.trackKind(plugin, player, playerId));
            case CLEAR_WANTED_POINTS -> PlayerActionConfirmMenu.open(player, plugin, criminalRecord, playerName,
                    PlayerActionConfirmMenu.Kind.CLEAR_WANTED_POINTS);
            case FORGIVE_ALL -> PlayerActionConfirmMenu.open(player, plugin, criminalRecord, playerName,
                    PlayerActionConfirmMenu.Kind.FORGIVE_ALL);
            case ADJUST_SENTENCE -> AdjustSentenceMenu.open(player, plugin, criminalRecord, playerName);
            case RELEASE -> PlayerActionConfirmMenu.open(player, plugin, criminalRecord, playerName,
                    PlayerActionConfirmMenu.Kind.RELEASE);
        }
    }

    /** Opens the jail list on top of the file, as {@code /hs admin jail} opens it. */
    private void sendToJail(@NotNull Player staff, @NotNull UUID playerId) {
        ScreenText<PlayerFileMenuSettings> text = text();
        Optional<Player> target = Visibility.of(plugin.plugin().getServer()).find(staff, playerId);
        if (target.isEmpty()) {
            refuse(staff, text.text(text.settings().noLongerAppliesStatus()));
            return;
        }
        List<Region> jailRegions = new ArrayList<>(plugin.policeRegionManager().getPoliceRegions(PoliceFlagType.JAIL));
        if (jailRegions.isEmpty()) {
            refuse(staff, text.text(text.settings().noJailsStatus()));
            return;
        }
        JailListMenu.open(plugin.jailHost(), staff, target.get(), jailRegions, MenuNavigator.Placement.ON_TOP);
    }

    private void refuse(@NotNull Player player, @NotNull Component reason) {
        MenuNavigator.replace(player, reopen(), StatusLine.error(reason));
    }
}
