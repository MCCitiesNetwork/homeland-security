package com.minecraftcitiesnetwork.homelandsecurity.replay;

import io.papermc.paper.dialog.Dialog;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import com.minecraftcitiesnetwork.homelandsecurity.api.replay.actor.ReplayActor;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogStyle;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.Breadcrumb;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ButtonRole;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuButton;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuDialogs;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.StatusLine;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.MenuNavigator;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.NavigableMenu;
import com.minecraftcitiesnetwork.homelandsecurity.replay.camera.ReplayCameraPermissions;
import com.minecraftcitiesnetwork.homelandsecurity.text.MessageKeys;
import com.minecraftcitiesnetwork.homelandsecurity.text.Messages;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.ArrayList;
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

    private final @NotNull ReplayHost plugin;
    private final @NotNull Player viewer;

    ReplayWatchMenu(@NotNull ReplayHost plugin, @NotNull Player viewer) {
        this.plugin = plugin;
        this.viewer = viewer;
    }

    @Override
    public @NotNull Dialog render(@NotNull StatusLine status) {
        DialogStyle style = plugin.dialogStyle();
        Optional<InvestigationReplayImp<?>> seated = seatedReplay(viewer);
        ReplaySettingsMenuConfig text = textFor(seated);

        List<MenuButton> buttons = new ArrayList<>();
        Optional<UUID> watched = seated.flatMap(replay ->
                ReplaySettingsMenu.controllerOf(replay).getSpectatedActor(viewer.getUniqueId()));
        seated.ifPresent(replay -> {
            for (ReplayActor actor : replay.actors()) {
                UUID actorId = actor.actorUniqueIdentifier();
                if (watched.filter(actorId::equals).isPresent() || !replay.cameraRig().isActorWatchable(actorId)) {
                    continue;
                }
                buttons.add(MenuDialogs.button(style, ButtonRole.ROW,
                        text.text(text.settings().watchRowLabel(), Map.of("%name%", actor.displayNameText())),
                        (player, _) -> watch(player, actorId)));
            }
        });
        // While watching the only participant on stage, the list is empty but somebody is on stage.
        DialogBody none = buttons.isEmpty() && watched.isEmpty()
                ? MenuDialogs.text(style, text.text(text.settings().watchNoneText()))
                : MenuDialogs.noLine();
        buttons.add(watched.isEmpty()
                ? MenuButton.none()
                : MenuDialogs.button(style, ButtonRole.SETTING, text.text(text.settings().watchRideLabel()),
                        (player, _) -> ride(player)));

        return MenuDialogs.screen(
                this,
                style,
                Breadcrumb.title(style, text.area(), watchSubject(text)),
                status,
                List.of(none),
                List.of(),
                buttons,
                MenuDialogs.backExit(style, viewer));
    }

    /** The text for the replay the viewer is seated in, or for none. */
    private @NotNull ReplaySettingsMenuConfig textFor(@NotNull Optional<InvestigationReplayImp<?>> seated) {
        return seated.map(replay -> ReplaySettingsMenu.text(plugin, replay))
                .orElseGet(() -> ReplaySettingsMenu.text(plugin));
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
        return watchSubject(textFor(seatedReplay(viewer)));
    }

    private static @NotNull Component watchSubject(@NotNull ReplaySettingsMenuConfig text) {
        return text.text(text.settings().watchSubjectMiniMessage());
    }

    /** What {@code /hs replay spectate <name>} calls, with the same off-stage refusal. */
    private void watch(@NotNull Player player, @NotNull UUID actorId) {
        Optional<InvestigationReplayImp<?>> seated = seatedReplay(player);
        ReplaySettingsMenuConfig text = textFor(seated);
        seated.ifPresentOrElse(replay -> {
            Optional<ReplayActor> actor = replay.actors().stream()
                    .filter(candidate -> candidate.actorUniqueIdentifier().equals(actorId))
                    .findFirst();
            if (actor.isEmpty()) {
                MenuNavigator.refresh(player);
                return;
            }
            String name = actor.get().displayNameText();
            if (!replay.cameraRig().isActorWatchable(actorId)) {
                MenuNavigator.complete(player, StatusLine.error(
                        text.text(text.settings().actorOffStageStatus(), Map.of("%name%", name))));
                return;
            }
            ReplaySettingsMenu.controllerOf(replay).spectate(player, actorId);
            Messages.send(player, MessageKeys.REPLAY_CAMERA_SPECTATING, Messages.value("name", name));
        }, () -> MenuNavigator.complete(player, StatusLine.error(text.text(text.settings().notSeatedStatus()))));
    }

    /** What {@code /hs replay spectate} with no name calls. */
    private void ride(@NotNull Player player) {
        seatedReplay(player).ifPresentOrElse(replay -> {
            ReplaySettingsMenu.controllerOf(replay).stopSpectating(player);
            Messages.send(player, MessageKeys.REPLAY_CAMERA_LOCKED);
        }, () -> {
            ReplaySettingsMenuConfig text = ReplaySettingsMenu.text(plugin);
            MenuNavigator.complete(player, StatusLine.error(text.text(text.settings().notSeatedStatus())));
        });
    }

    private @NotNull Optional<InvestigationReplayImp<?>> seatedReplay(@NotNull Player player) {
        return ReplaySettingsMenu.seatedReplay(plugin, player, ReplayCameraPermissions.SPECTATE);
    }
}
