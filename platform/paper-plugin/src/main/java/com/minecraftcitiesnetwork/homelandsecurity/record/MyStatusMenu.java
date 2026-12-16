package com.minecraftcitiesnetwork.homelandsecurity.record;

import com.minecraftcitiesnetwork.homelandsecurity.api.profile.PlayerNames;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.CriminalRecord;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.WantedLevelHistoryEntryDto;
import com.minecraftcitiesnetwork.homelandsecurity.api.region.Region;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogStyle;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenText;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.Breadcrumb;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ButtonRole;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuButton;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuDialogs;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.StatusLine;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.MenuNavigator;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.NavigableMenu;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.Opening;
import com.minecraftcitiesnetwork.homelandsecurity.duel.DuelChallengeMenu;
import com.minecraftcitiesnetwork.homelandsecurity.fine.Cents;
import com.minecraftcitiesnetwork.homelandsecurity.fine.MyDebtsMenu;
import com.minecraftcitiesnetwork.homelandsecurity.investigation.fight.CombatState;
import com.minecraftcitiesnetwork.homelandsecurity.jail.OutstandingSentence;
import com.minecraftcitiesnetwork.homelandsecurity.jail.WantedChargeLedger;
import com.minecraftcitiesnetwork.homelandsecurity.jail.surrender.SurrenderConfirmMenu;
import com.minecraftcitiesnetwork.homelandsecurity.jail.surrender.SurrenderService;
import com.minecraftcitiesnetwork.homelandsecurity.killlimit.KillCounts;
import com.minecraftcitiesnetwork.homelandsecurity.record.wanted.WantedLevelHistoryMenu;
import com.minecraftcitiesnetwork.homelandsecurity.util.DurationUtil;
import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

/**
 * A player's own status: wanted points, the sentence and fines a jailing would bring, unpaid fines,
 * and the kills counted against them. From here they open their wanted points and debts, challenge
 * someone to a duel, turn themselves in where they may, and switch consent.
 */
public class MyStatusMenu implements NavigableMenu {

    private final @NotNull CriminalRecord criminalRecord;
    private final @NotNull RecordHost plugin;
    private final @NotNull Player viewer;
    private final @NotNull ScreenText<MyStatusMenuSettings> text;

    private MyStatusMenu(@NotNull CriminalRecord criminalRecord, @NotNull RecordHost plugin,
                         @NotNull Player viewer) {
        this.criminalRecord = criminalRecord;
        this.plugin = plugin;
        this.viewer = viewer;
        this.text = new ScreenText<>(plugin.myStatusMenuConfig(), Map.of("%player_name%", viewer.getName()));
    }

    /** Loads the viewer's record, then opens the screen where {@code placement} says. Main thread. */
    public static void open(@NotNull Player viewer, @NotNull RecordHost plugin,
                            @NotNull MenuNavigator.Placement placement) {
        MenuNavigator.show(plugin, viewer, placement,
                plugin.playerRecordManager().getOrCreateCriminalRecord(viewer.getUniqueId()),
                record -> Opening.screen(new MyStatusMenu(record, plugin, viewer)));
    }

    /** Opens the screen for a record already in hand, where {@code placement} says. Main thread. */
    public static void open(@NotNull Player viewer, @NotNull RecordHost plugin,
                            @NotNull CriminalRecord criminalRecord, @NotNull MenuNavigator.Placement placement) {
        MenuNavigator.show(plugin, viewer, placement, CompletableFuture.completedFuture(criminalRecord),
                record -> Opening.screen(new MyStatusMenu(record, plugin, viewer)));
    }

    /**
     * Whether Turn Yourself In is offered: the player may surrender, is standing in a processing room
     * with a jail bound to it, and the surrender rules allow it now. The same checks the surrender
     * screen makes before it opens.
     *
     * @param permitted        whether the player holds the surrender permission
     * @param inProcessingRoom whether they are standing in a processing room
     * @param jailBound        whether that room has a jail bound to it
     * @param availability     what the surrender rules say
     */
    static boolean offersSurrender(boolean permitted, boolean inProcessingRoom, boolean jailBound,
                                   @NotNull SurrenderService.Availability availability) {
        return permitted && inProcessingRoom && jailBound && availability == SurrenderService.Availability.ALLOWED;
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return new MyStatusMenu(criminalRecord, plugin, viewer);
    }

    @Override
    public @NotNull Component subject() {
        return text.text(text.settings().backSubject());
    }

    @Override
    public @NotNull Dialog render(@NotNull StatusLine status) {
        DialogStyle current = plugin.dialogStyle();
        MyStatusMenuSettings settings = text.settings();
        Map<String, String> values = values();

        List<DialogBody> body = new ArrayList<>();
        for (String template : List.of(settings.wantedLevelMiniMessage(), settings.outstandingPointsMiniMessage(),
                settings.nextSentenceMiniMessage(), settings.jailingFinesMiniMessage(),
                settings.unpaidDebtMiniMessage())) {
            body.add(MenuDialogs.text(current, text.text(template, values)));
        }
        killLines().forEach(line -> body.add(MenuDialogs.text(current, line)));

        boolean consented = plugin.killConsentManager().hasConsented(viewer.getUniqueId());
        return MenuDialogs.screen(
                this,
                current,
                Breadcrumb.title(current, text.area(), text.title()),
                status,
                body,
                List.of(),
                List.of(
                        MenuDialogs.button(current, ButtonRole.OPEN, text.text(settings.wantedPointsLabel()),
                                (player, _) -> WantedLevelHistoryMenu.open(player, plugin, criminalRecord,
                                        viewer.getName(), MenuNavigator.Placement.ON_TOP)),
                        myDebtsButton(current),
                        duelButton(current),
                        surrenderButton(current),
                        MenuDialogs.button(current, ButtonRole.SETTING,
                                text.text(consented ? settings.consentOnLabel() : settings.consentOffLabel()),
                                (player, _) -> switchConsent(player))),
                MenuDialogs.backExit(current, viewer));
    }

    /** The placeholders of the status lines. */
    private @NotNull Map<String, String> values() {
        List<WantedLevelHistoryEntryDto> outstanding = WantedChargeLedger.outstandingEntries(criminalRecord);
        int outstandingPoints = 0;
        for (WantedLevelHistoryEntryDto entry : outstanding) {
            outstandingPoints += entry.newWantedLevel() - entry.previousWantedLevel();
        }
        long sentenceMs = sentenceMs();
        long owed = CriminalRecordPlaceholders.owedBy(plugin, viewer.getUniqueId());
        return Map.of(
                "%wanted_level%", String.valueOf(criminalRecord.wantedLevel()),
                "%outstanding_points%", String.valueOf(outstandingPoints),
                "%sentence%", sentenceMs > 0L ? DurationUtil.format(sentenceMs) : text.settings().noneText(),
                "%fines%", Cents.format(plugin.payoutService(), WantedChargeLedger.fineCents(outstanding)),
                "%debt%", Cents.format(plugin.payoutService(), owed));
    }

    /**
     * The sentence a jailing would give now, the figure the jail screen opens on. A fugitive goes back
     * to the sentence they ran from, which only the surrender service knows; until it has started the
     * outstanding wanted points are added up directly.
     */
    private long sentenceMs() {
        return plugin.findSurrenderService()
                .map(surrenders -> surrenders.arrestSentenceMsFor(viewer, criminalRecord))
                .orElseGet(() -> TimeUnit.MINUTES.toMillis(
                        OutstandingSentence.minutes(criminalRecord, plugin.jailMenuConfigProvider())));
    }

    /**
     * The kill limit lines, from {@code kill-limit-config.yml}: the total, then one line per victim
     * with the most kills first. A limit switched off has no line.
     */
    private @NotNull List<Component> killLines() {
        return plugin.findKillLimitConfig().flatMap(limits -> plugin.findKillLimitManager().map(manager -> {
            KillCounts counts = manager.killsOf(viewer.getUniqueId());
            MyStatusMenuSettings settings = text.settings();

            List<Component> lines = new ArrayList<>();
            if (limits.totalKillLimit() > 0) {
                lines.add(text.text(settings.killsTotalMiniMessage(), Map.of(
                        "%kills%", String.valueOf(counts.total()),
                        "%limit%", String.valueOf(limits.totalKillLimit()),
                        "%decay%", DurationUtil.format(limits.totalDecayMillis()))));
            }
            if (limits.perVictimKillLimit() > 0) {
                String decay = DurationUtil.format(limits.perVictimDecayMillis());
                counts.perVictim().entrySet().stream()
                        .map(entry -> Map.entry(PlayerNames.displayName(entry.getKey()), entry.getValue()))
                        .sorted(Map.Entry.<String, Integer>comparingByValue(Comparator.reverseOrder())
                                .thenComparing(Map.Entry.comparingByKey()))
                        .forEach(entry -> lines.add(text.text(settings.killsVictimMiniMessage(), Map.of(
                                "%victim%", entry.getKey(),
                                "%kills%", String.valueOf(entry.getValue()),
                                "%limit%", String.valueOf(limits.perVictimKillLimit()),
                                "%decay%", decay))));
            }
            return lines;
        })).orElse(List.of());
    }

    /** My Debts, for a player who may open it once the debts have loaded. */
    private @NotNull MenuButton myDebtsButton(@NotNull DialogStyle style) {
        if (!MyDebtsMenu.PERMISSION.has(viewer) || plugin.findFineDebts().isEmpty()) {
            return MenuButton.none();
        }
        return MenuDialogs.button(style, ButtonRole.OPEN, text.text(text.settings().myDebtsLabel()),
                (player, _) -> MyDebtsMenu.open(player, plugin.fineHost(), MenuNavigator.Placement.ON_TOP));
    }

    /** Challenge to a Duel, for a player who may duel. */
    private @NotNull MenuButton duelButton(@NotNull DialogStyle style) {
        if (!DuelChallengeMenu.PERMISSION.has(viewer)) {
            return MenuButton.none();
        }
        return MenuDialogs.button(style, ButtonRole.OPEN, text.text(text.settings().duelLabel()),
                (player, _) -> DuelChallengeMenu.open(player, plugin, MenuNavigator.Placement.ON_TOP));
    }

    private @NotNull MenuButton surrenderButton(@NotNull DialogStyle style) {
        if (surrenderRoom().isEmpty()) {
            return MenuButton.none();
        }
        return MenuDialogs.button(style, ButtonRole.OPEN, text.text(text.settings().surrenderLabel()),
                (player, _) -> openSurrender(player));
    }

    /** The processing room the viewer may turn themselves in at right now. */
    private @NotNull Optional<Region> surrenderRoom() {
        if (!SurrenderConfirmMenu.PERMISSION.has(viewer)) {
            return Optional.empty();
        }
        return plugin.findSurrenderService().flatMap(surrenders -> surrenders.processingRoomAt(viewer).filter(room -> {
            boolean jailBound = plugin.findJailingManager()
                    .map(jailing -> jailing.findJailForProcessingRoom(room).isPresent())
                    .orElse(false);
            return offersSurrender(true, true, jailBound, surrenders.availabilityFor(viewer, criminalRecord));
        }));
    }

    private void openSurrender(@NotNull Player player) {
        surrenderRoom().ifPresentOrElse(
                room -> SurrenderConfirmMenu.open(plugin.jailHost(), player, room, false, MenuNavigator.Placement.ON_TOP),
                () -> refuse(player, text.settings().surrenderUnavailableStatus()));
    }

    private void switchConsent(@NotNull Player player) {
        if (CombatState.isInCombat(plugin.fightManager(), plugin.fightLimits(), plugin.plugin().getServer(), player.getUniqueId())) {
            refuse(player, text.settings().consentInCombatStatus());
            return;
        }
        boolean consented = !plugin.killConsentManager().hasConsented(player.getUniqueId());
        plugin.killConsentManager().setConsenting(player, consented);
        MenuNavigator.replace(player, reopen(), StatusLine.ok(text.text(consented
                ? text.settings().consentOnStatus() : text.settings().consentOffStatus())));
    }

    private void refuse(@NotNull Player player, @NotNull String template) {
        MenuNavigator.replace(player, reopen(), StatusLine.error(text.text(template)));
    }
}
