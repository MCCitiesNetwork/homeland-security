package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.replay;

import io.papermc.paper.dialog.Dialog;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.gameplay.replay.actor.ReplayActor;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.DialogStyle;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.replay.ReplaySettingsMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.Breadcrumb;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.ButtonRole;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuButton;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuDialogs;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.StatusLine;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.NavigableMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.replay.InvestigationReplayImp;
import net.democracycraft.homelandSecurity.internal.gameplay.replay.camera.ReplayCameraPermissions;
import net.democracycraft.homelandSecurity.internal.util.message.MessageKeys;
import net.democracycraft.homelandSecurity.internal.util.message.Messages;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Watch From a Player: the participants of the replay the viewer is seated in, one row each.
 * <p>
 * A row calls what {@code /hs replay spectate <name>} calls, and Back to the Camera Ride what
 * {@code /hs replay spectate} with no name calls. Both put the viewer back in the world, so they
 * close the screen and answer in chat. Only participants on stage at build time are listed, and
 * not the one already being watched. A click re-checks the seat and the stage, since the playhead
 * may have moved.
 */
public class ReplayWatchMenu implements NavigableMenu {

    private final @NotNull HomelandSecurity plugin;
    private final @NotNull Player viewer;

    ReplayWatchMenu(@NotNull HomelandSecurity plugin, @NotNull Player viewer) {
        this.plugin = plugin;
        this.viewer = viewer;
    }

    @Override
    public @NotNull Dialog render(@Nullable StatusLine status) {
        DialogStyle style = plugin.getDialogStyle();
        InvestigationReplayImp<?> replay = seatedReplay(viewer);
        ReplaySettingsMenuConfig text = ReplaySettingsMenu.text(plugin, replay);

        List<MenuButton> buttons = new ArrayList<>();
        @Nullable UUID watched = null;
        if (replay != null) {
            watched = ReplaySettingsMenu.controllerOf(replay).getSpectatedActor(viewer.getUniqueId()).orElse(null);
            for (ReplayActor actor : replay.getActors()) {
                UUID actorId = actor.getActorUniqueIdentifier();
                if (actorId.equals(watched) || !replay.getCameraRig().isActorWatchable(actorId)) {
                    continue;
                }
                buttons.add(MenuDialogs.button(style, ButtonRole.ROW,
                        text.text(text.settings().watchRowLabel(), Map.of("%name%", actor.getDisplayNameText())),
                        null, (player, _) -> watch(player, actorId)));
            }
        }
        // While watching the only participant on stage, the list is empty but somebody is on stage.
        Component none = buttons.isEmpty() && watched == null ? text.text(text.settings().watchNoneText()) : null;
        buttons.add(watched == null
                ? null
                : MenuDialogs.button(style, ButtonRole.SETTING, text.text(text.settings().watchRideLabel()), null,
                        (player, _) -> ride(player)));

        return MenuDialogs.screen(
                this,
                style,
                Breadcrumb.title(style, text.area(), watchSubject(text)),
                status,
                Collections.singletonList(MenuDialogs.text(style, none)),
                List.of(),
                buttons,
                MenuDialogs.backExit(style, viewer));
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return new ReplayWatchMenu(plugin, viewer);
    }

    /** What {@code /hs replay}, the settings screen's way in, asks. */
    @Override
    public boolean permitted(@NotNull Player player) {
        return ReplaySettingsMenu.PERMISSION.has(player);
    }

    @Override
    public @NotNull Component subject() {
        return watchSubject(ReplaySettingsMenu.text(plugin, seatedReplay(viewer)));
    }

    private static @NotNull Component watchSubject(@NotNull ReplaySettingsMenuConfig text) {
        return text.text(text.settings().watchSubjectMiniMessage());
    }

    /** What {@code /hs replay spectate <name>} calls, with the same off-stage refusal. */
    private void watch(@NotNull Player player, @NotNull UUID actorId) {
        InvestigationReplayImp<?> replay = seatedReplay(player);
        ReplaySettingsMenuConfig text = ReplaySettingsMenu.text(plugin, replay);
        if (replay == null) {
            MenuNavigator.complete(player, StatusLine.error(text.text(text.settings().notSeatedStatus())));
            return;
        }
        Optional<ReplayActor> actor = replay.getActors().stream()
                .filter(candidate -> candidate.getActorUniqueIdentifier().equals(actorId))
                .findFirst();
        if (actor.isEmpty()) {
            MenuNavigator.refresh(player);
            return;
        }
        String name = actor.get().getDisplayNameText();
        if (!replay.getCameraRig().isActorWatchable(actorId)) {
            MenuNavigator.complete(player, StatusLine.error(
                    text.text(text.settings().actorOffStageStatus(), Map.of("%name%", name))));
            return;
        }
        ReplaySettingsMenu.controllerOf(replay).spectate(player, actorId);
        Messages.send(player, MessageKeys.REPLAY_CAMERA_SPECTATING, Messages.value("name", name));
    }

    /** What {@code /hs replay spectate} with no name calls. */
    private void ride(@NotNull Player player) {
        InvestigationReplayImp<?> replay = seatedReplay(player);
        if (replay == null) {
            ReplaySettingsMenuConfig text = ReplaySettingsMenu.text(plugin, null);
            MenuNavigator.complete(player, StatusLine.error(text.text(text.settings().notSeatedStatus())));
            return;
        }
        ReplaySettingsMenu.controllerOf(replay).spectate(player, null);
        Messages.send(player, MessageKeys.REPLAY_CAMERA_LOCKED);
    }

    private @Nullable InvestigationReplayImp<?> seatedReplay(@NotNull Player player) {
        return ReplaySettingsMenu.seatedReplay(plugin, player, ReplayCameraPermissions.SPECTATE);
    }
}
