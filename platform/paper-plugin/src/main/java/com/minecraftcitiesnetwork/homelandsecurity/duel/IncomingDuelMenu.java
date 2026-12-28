package com.minecraftcitiesnetwork.homelandsecurity.duel;

import com.minecraftcitiesnetwork.homelandsecurity.presence.Visibility;
import com.minecraftcitiesnetwork.homelandsecurity.api.profile.PlayerNames;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.DialogStyle;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.ScreenText;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ButtonRole;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.ConfirmScreen;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuButton;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.MenuDialogs;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.menu.StatusLine;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.MenuNavigator;
import com.minecraftcitiesnetwork.homelandsecurity.dialog.nav.NavigableMenu;
import com.minecraftcitiesnetwork.homelandsecurity.util.DurationUtil;
import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * The screen a challenged player is shown. Accept does what {@code /duel accept <player>} does, and
 * Decline, in the exit slot, what {@code /duel decline <player>} does. Escape runs the exit, so it
 * declines as well. An accept that is refused shows the screen again with a line saying why. Once the
 * challenge has gone or the challenger is offline, the screen offers no Accept, and Close in place of
 * Decline.
 */
public class IncomingDuelMenu extends ConfirmScreen {

    /** This feature's view of the plugin, beside the base class's, which keeps only what every confirmation needs. */
    private final @NotNull DuelHost duelHost;

    private final @NotNull UUID viewer;
    private final @NotNull UUID challengerId;
    private final @NotNull String challengerName;
    private final @NotNull IncomingDuelMenuConfig text;

    private IncomingDuelMenu(@NotNull DuelHost plugin,
                             @NotNull UUID viewer,
                             @NotNull UUID challengerId,
                             @NotNull String challengerName) {
        super(plugin);
        this.duelHost = plugin;
        this.viewer = viewer;
        this.challengerId = challengerId;
        this.challengerName = challengerName;
        this.text = new IncomingDuelMenuConfig(plugin.incomingDuelMenuConfig(),
                placeholders(plugin.duelManager(), viewer, challengerId));
    }

    /**
     * Shows the challenge to the player challenged, as the start of a fresh trail.
     *
     * @param challenged who was challenged
     * @param challenger who challenged them
     */
    public static void openRoot(@NotNull Player challenged, @NotNull DuelHost plugin, @NotNull Player challenger) {
        MenuNavigator.openRoot(challenged, new IncomingDuelMenu(plugin, challenged.getUniqueId(),
                challenger.getUniqueId(), challenger.getName()));
    }

    private static @NotNull Map<String, String> placeholders(@NotNull DuelManager duels,
                                                             @NotNull UUID viewer,
                                                             @NotNull UUID challengerId) {
        return Map.of(
                "%challenger_name%", PlayerNames.displayName(challengerId),
                "%duration%", DurationUtil.format(duels.durationMillis()),
                "%expires_in%", DurationUtil.format(duels.challengeRemainingMillis(challengerId, viewer)));
    }

    /** Accepting needs {@code duel}, as {@code /duel accept} does. */
    @Override
    public boolean permitted(@NotNull Player player) {
        return DuelChallengeMenu.PERMISSION.has(player);
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return new IncomingDuelMenu(duelHost, viewer, challengerId, challengerName);
    }

    @Override
    protected @NotNull ScreenText<?> text() {
        return text;
    }

    @Override
    protected @NotNull List<? extends DialogBody> details(@NotNull DialogStyle style) {
        return List.of(
                MenuDialogs.text(style, text.text(text.settings().challengedMiniMessage())),
                MenuDialogs.text(style, text.text(text.settings().infoMiniMessage())),
                MenuDialogs.text(style, text.text(text.settings().expiryMiniMessage())));
    }

    @Override
    protected @NotNull ButtonRole role() {
        return ButtonRole.ACTION;
    }

    @Override
    protected @NotNull Component confirmLabel() {
        return text.text(text.settings().acceptLabel());
    }

    /** Accept, only while the challenge stands and the challenger is online. */
    @Override
    protected boolean canAct(@NotNull Player player) {
        return Visibility.of(duelHost.plugin().getServer()).find(player, challengerId).isPresent()
                && duelHost.duelManager().hasChallenge(challengerId, player.getUniqueId());
    }

    /** Decline, which Escape runs as well. Close once there is no challenge left to decline. */
    @Override
    protected @NotNull MenuButton exit(@NotNull DialogStyle style, boolean offered) {
        if (!offered) {
            return MenuDialogs.cancelExit(style, style.closeLabel());
        }
        return MenuDialogs.exit(style, text.text(text.settings().declineLabel()), (clicking, _) -> decline(clicking));
    }

    /** Accepts. The duel starts, which puts the player in the world, so the dialog closes. */
    @Override
    protected @NotNull CompletableFuture<Outcome> act(@NotNull Player player,
                                                                @NotNull DialogResponseView response) {
        Optional<DuelActions.Refused> refused = DuelScreens.actions(duelHost).accept(player, challengerName);
        if (refused.isPresent()) {
            return Outcome.refused(StatusLine.error(text.refusedStatus(refused.get()))).now();
        }
        player.closeDialog();
        return Outcome.inWorld().now();
    }

    /** Declines, then leaves the screen. A challenge already gone has nothing left to decline. */
    private void decline(@NotNull Player player) {
        DuelScreens.actions(duelHost).decline(player, challengerName);
        MenuNavigator.back(player);
    }
}
