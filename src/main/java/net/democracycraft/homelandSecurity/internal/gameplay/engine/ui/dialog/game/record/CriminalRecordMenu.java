package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record;

import io.papermc.paper.dialog.Dialog;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.record.CriminalRecord;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.DialogStyle;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record.CriminalRecordMenuSettings;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.jail.JailHistoryMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.Breadcrumb;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.ButtonRole;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuDialogs;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.StatusLine;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.NavigableMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.Opening;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.Pending;
import net.democracycraft.homelandSecurity.internal.util.permission.SelfOrOther;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * A player's criminal record: what is on file about them, and the screens for their cases, wanted
 * points and jailings.
 */
public class CriminalRecordMenu implements NavigableMenu {

    /** Who may read a criminal record, by the nodes {@code /hs record criminal} checks. */
    public static final SelfOrOther READ = SelfOrOther.of(HomelandSecurityPermission.RECORD_CRIMINAL_SELF,
            HomelandSecurityPermission.RECORD_CRIMINAL_OTHER);

    private final @NotNull HomelandSecurity plugin;
    private final @NotNull Player viewer;
    private final @NotNull CriminalRecord criminalRecord;
    private final @NotNull String playerName;

    /** Worked out the first time the screen is drawn: the fines owed are read from the live debts. */
    private @Nullable ScreenText<CriminalRecordMenuSettings> text;

    private CriminalRecordMenu(
            @NotNull HomelandSecurity plugin,
            @NotNull Player viewer,
            @NotNull CriminalRecord criminalRecord,
            @NotNull String playerName) {
        this.plugin = plugin;
        this.viewer = viewer;
        this.criminalRecord = criminalRecord;
        this.playerName = playerName;
    }

    /** The screen for a record already in hand. */
    public static @NotNull CriminalRecordMenu create(@NotNull Player viewer, @NotNull HomelandSecurity plugin,
                                                     @NotNull CriminalRecord criminalRecord, @NotNull String playerName) {
        return new CriminalRecordMenu(plugin, viewer, criminalRecord, playerName);
    }

    /** Opens a record already in hand, where {@code placement} says. */
    public static void open(@NotNull Player viewer, @NotNull HomelandSecurity plugin,
                            @NotNull CriminalRecord criminalRecord, @NotNull String playerName,
                            @NotNull MenuNavigator.Placement placement) {
        MenuNavigator.show(plugin, viewer, placement, Pending.now(create(viewer, plugin, criminalRecord, playerName)));
    }

    /** Loads the record of {@code owner}, then opens it where {@code placement} says. */
    public static void open(@NotNull Player viewer, @NotNull HomelandSecurity plugin, @NotNull UUID owner,
                            @NotNull String playerName, @NotNull MenuNavigator.Placement placement) {
        MenuNavigator.show(plugin, viewer, placement, plugin.getPlayerRecordManager().getOrCreateCriminalRecord(owner),
                record -> Opening.screen(create(viewer, plugin, record, playerName)));
    }

    /** Whether {@code viewer} may read the record of {@code owner}: their own, or anyone's with the permission. */
    public static boolean mayRead(@NotNull Player viewer, @NotNull UUID owner) {
        return READ.allows(viewer, owner);
    }

    /** {@link #mayRead(Player, UUID)} for {@code record}'s owner: the gate of every screen showing part of it. */
    public static boolean mayRead(@NotNull Player viewer, @NotNull CriminalRecord record) {
        return mayRead(viewer, record.getOwnerUniqueIdentifier());
    }

    @Override
    public boolean permitted(@NotNull Player player) {
        return mayRead(player, criminalRecord);
    }

    private @NotNull CriminalRecordMenuSettings settings() {
        return plugin.getCriminalRecordMenuConfig();
    }

    private @NotNull ScreenText<CriminalRecordMenuSettings> text() {
        if (text == null) {
            text = new ScreenText<>(settings(), CriminalRecordPlaceholders.of(criminalRecord, playerName, plugin));
        }
        return text;
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return new CriminalRecordMenu(plugin, viewer, criminalRecord, playerName);
    }

    /** The title, bound with the name only: the screens under this one read it for their Back button. */
    @Override
    public @NotNull Component subject() {
        return new ScreenText<>(settings(), Map.of("%player_name%", playerName)).title();
    }

    @Override
    public @NotNull Dialog render(@Nullable StatusLine status) {
        DialogStyle current = plugin.getDialogStyle();
        ScreenText<CriminalRecordMenuSettings> text = text();
        CriminalRecordMenuSettings settings = text.settings();
        return MenuDialogs.screen(
                this,
                current,
                Breadcrumb.title(current, text.area(), text.title()),
                status,
                List.of(
                        MenuDialogs.text(current, text.text(settings.playerNameMiniMessage())),
                        MenuDialogs.text(current, text.text(settings.createdAtMiniMessage())),
                        MenuDialogs.text(current, text.text(settings.wantedLevelLabelMiniMessage())),
                        MenuDialogs.text(current, text.text(settings.involvedInvestigationsLabelMiniMessage())),
                        MenuDialogs.text(current, text.text(settings.outstandingDebtLabelMiniMessage()))),
                List.of(),
                List.of(
                        MenuDialogs.button(current, ButtonRole.OPEN, text.text(settings.caseHistoryLabel()), null,
                                (player, _) -> RecordInvestigationListMenu.open(player, plugin, playerName,
                                        criminalRecord.getInvolvedInvestigations(), this::permitted)),
                        MenuDialogs.button(current, ButtonRole.OPEN, text.text(settings.wantedPointsLabel()), null,
                                (player, _) -> WantedLevelHistoryMenu.open(player, plugin, criminalRecord,
                                        playerName, MenuNavigator.Placement.ON_TOP)),
                        MenuDialogs.button(current, ButtonRole.OPEN, text.text(settings.jailHistoryLabel()), null,
                                (player, _) -> JailHistoryMenu.open(player, plugin, criminalRecord, playerName,
                                        MenuNavigator.Placement.ON_TOP))),
                MenuDialogs.backExit(current, viewer));
    }
}
