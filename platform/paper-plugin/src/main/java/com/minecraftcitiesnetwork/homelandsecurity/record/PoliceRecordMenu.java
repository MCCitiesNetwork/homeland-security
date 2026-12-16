package com.minecraftcitiesnetwork.homelandsecurity.record;

import io.papermc.paper.dialog.Dialog;
import com.minecraftcitiesnetwork.homelandsecurity.api.record.PoliceRecord;
import com.minecraftcitiesnetwork.homelandsecurity.api.util.DisplayValues;
import com.minecraftcitiesnetwork.homelandsecurity.api.permission.HomelandSecurityPermission;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogStyle;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenText;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.Breadcrumb;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ButtonRole;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuDialogs;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.StatusLine;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.MenuNavigator;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.NavigableMenu;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.Opening;
import com.minecraftcitiesnetwork.homelandsecurity.permission.SelfOrOther;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * An officer's police record: what is on file about them, and the cases they closed.
 */
public class PoliceRecordMenu implements NavigableMenu {

    /** Who may read a police record, by the nodes {@code /hs record police} checks. */
    public static final @NotNull SelfOrOther READ = SelfOrOther.of(HomelandSecurityPermission.RECORD_POLICE_SELF,
            HomelandSecurityPermission.RECORD_POLICE_OTHER);

    private final @NotNull RecordHost plugin;
    private final @NotNull Player viewer;
    private final @NotNull PoliceRecord policeRecord;
    private final @NotNull String playerName;
    private final @NotNull ScreenText<PoliceRecordMenuSettings> text;

    private PoliceRecordMenu(
            @NotNull RecordHost plugin,
            @NotNull Player viewer,
            @NotNull PoliceRecord policeRecord,
            @NotNull String playerName) {
        this.plugin = plugin;
        this.viewer = viewer;
        this.policeRecord = policeRecord;
        this.playerName = playerName;
        this.text = new ScreenText<>(plugin.policeRecordMenuConfig(), Map.of(
                "%player_name%", playerName,
                "%created_at%", DisplayValues.dateTime(policeRecord.createdAtEpochMs()),
                "%completed_count%", String.valueOf(policeRecord.completedInvestigations().size())));
    }

    /** Loads the police record of {@code owner}, then opens it where {@code placement} says. */
    public static void open(@NotNull Player viewer, @NotNull RecordHost plugin, @NotNull UUID owner,
                            @NotNull String playerName, @NotNull MenuNavigator.Placement placement) {
        MenuNavigator.show(plugin, viewer, placement, plugin.playerRecordManager().getOrCreatePoliceRecord(owner),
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
        return mayRead(player, policeRecord.ownerUniqueIdentifier());
    }

    @Override
    public @NotNull Component subject() {
        return text.title();
    }

    @Override
    public @NotNull Dialog render(@NotNull StatusLine status) {
        DialogStyle current = plugin.dialogStyle();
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
                List.of(MenuDialogs.button(current, ButtonRole.OPEN, text.text(settings.caseArchiveLabel()),
                        (player, _) -> RecordInvestigationListMenu.open(player, plugin, playerName,
                                policeRecord.completedInvestigations(), this::permitted))),
                MenuDialogs.backExit(current, viewer));
    }
}
