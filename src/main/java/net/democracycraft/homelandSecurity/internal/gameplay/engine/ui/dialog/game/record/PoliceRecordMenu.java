package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.record;

import io.papermc.paper.dialog.Dialog;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.record.PoliceRecord;
import net.democracycraft.homelandSecurity.api.util.DisplayValues;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.DialogStyle;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.record.PoliceRecordMenuSettings;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.Breadcrumb;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.ButtonRole;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuDialogs;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.StatusLine;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.NavigableMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.Opening;
import net.democracycraft.homelandSecurity.internal.util.permission.SelfOrOther;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * An officer's police record: what is on file about them, and the cases they closed.
 */
public class PoliceRecordMenu implements NavigableMenu {

    /** Who may read a police record, by the nodes {@code /hs record police} checks. */
    public static final SelfOrOther READ = SelfOrOther.of(HomelandSecurityPermission.RECORD_POLICE_SELF,
            HomelandSecurityPermission.RECORD_POLICE_OTHER);

    private final @NotNull HomelandSecurity plugin;
    private final @NotNull Player viewer;
    private final @NotNull PoliceRecord policeRecord;
    private final @NotNull String playerName;
    private final @NotNull ScreenText<PoliceRecordMenuSettings> text;

    private PoliceRecordMenu(
            @NotNull HomelandSecurity plugin,
            @NotNull Player viewer,
            @NotNull PoliceRecord policeRecord,
            @NotNull String playerName) {
        this.plugin = plugin;
        this.viewer = viewer;
        this.policeRecord = policeRecord;
        this.playerName = playerName;
        this.text = new ScreenText<>(plugin.getPoliceRecordMenuConfig(), Map.of(
                "%player_name%", playerName,
                "%created_at%", DisplayValues.dateTime(policeRecord.getCreatedAtEpochMs()),
                "%completed_count%", String.valueOf(policeRecord.getCompletedInvestigations().size())));
    }

    /** Loads the police record of {@code owner}, then opens it where {@code placement} says. */
    public static void open(@NotNull Player viewer, @NotNull HomelandSecurity plugin, @NotNull UUID owner,
                            @NotNull String playerName, @NotNull MenuNavigator.Placement placement) {
        MenuNavigator.show(plugin, viewer, placement, plugin.getPlayerRecordManager().getOrCreatePoliceRecord(owner),
                record -> Opening.screen(new PoliceRecordMenu(plugin, viewer, record, playerName)));
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return new PoliceRecordMenu(plugin, viewer, policeRecord, playerName);
    }

    /** Whether {@code viewer} may read the police record of {@code owner}, by the nodes {@code /hs record police} checks. */
    static boolean mayRead(@NotNull Player viewer, @NotNull UUID owner) {
        return READ.allows(viewer, owner);
    }

    @Override
    public boolean permitted(@NotNull Player player) {
        return mayRead(player, policeRecord.getOwnerUniqueIdentifier());
    }

    @Override
    public @NotNull Component subject() {
        return text.title();
    }

    @Override
    public @NotNull Dialog render(@Nullable StatusLine status) {
        DialogStyle current = plugin.getDialogStyle();
        PoliceRecordMenuSettings settings = text.settings();
        return MenuDialogs.screen(
                this,
                current,
                Breadcrumb.title(current, text.area(), text.title()),
                status,
                List.of(
                        MenuDialogs.text(current, text.text(settings.playerNameMiniMessage())),
                        MenuDialogs.text(current, text.text(settings.createdAtMiniMessage())),
                        MenuDialogs.text(current, text.text(settings.completedInvestigationsLabelMiniMessage()))),
                List.of(),
                List.of(MenuDialogs.button(current, ButtonRole.OPEN, text.text(settings.caseArchiveLabel()), null,
                        (player, _) -> RecordInvestigationListMenu.open(player, plugin, playerName,
                                policeRecord.getCompletedInvestigations(), this::permitted))),
                MenuDialogs.backExit(current, viewer));
    }
}
