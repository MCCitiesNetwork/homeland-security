package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.duel;

import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.util.PlayerNames;
import net.democracycraft.homelandSecurity.internal.gameplay.duel.DuelActions;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.DialogStyle;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.duel.IncomingDuelMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.ButtonRole;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.ConfirmScreen;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuButton;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuDialogs;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.StatusLine;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.NavigableMenu;
import net.democracycraft.homelandSecurity.internal.service.DuelManager;
import net.democracycraft.homelandSecurity.internal.util.DurationUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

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

    private final @NotNull UUID viewer;
    private final @NotNull UUID challengerId;
    private final @NotNull String challengerName;
    private final @NotNull IncomingDuelMenuConfig text;

    private IncomingDuelMenu(@NotNull HomelandSecurity plugin,
                             @NotNull UUID viewer,
                             @NotNull UUID challengerId,
                             @NotNull String challengerName) {
        super(plugin);
        this.viewer = viewer;
        this.challengerId = challengerId;
        this.challengerName = challengerName;
        this.text = new IncomingDuelMenuConfig(plugin.getIncomingDuelMenuConfig(),
                placeholders(plugin.getDuelManager(), viewer, challengerId));
    }

    /**
     * Shows the challenge to the player challenged, as the start of a fresh trail.
     *
     * @param challenged who was challenged
     * @param challenger who challenged them
     */
    public static void openRoot(@NotNull Player challenged, @NotNull HomelandSecurity plugin, @NotNull Player challenger) {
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
        return new IncomingDuelMenu(plugin, viewer, challengerId, challengerName);
    }

    @Override
    protected @NotNull ScreenText<?> text() {
        return text;
    }

    @Override
    protected @NotNull List<? extends @Nullable DialogBody> details(@NotNull DialogStyle style) {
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
        return plugin.getServer().getPlayer(challengerId) != null
                && plugin.getDuelManager().hasChallenge(challengerId, player.getUniqueId());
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
    protected @NotNull CompletableFuture<@Nullable Outcome> act(@NotNull Player player,
                                                                @NotNull DialogResponseView response) {
        Optional<DuelActions.Refused> refused = DuelScreens.actions(plugin).accept(player, challengerName);
        if (refused.isPresent()) {
            return Outcome.refused(StatusLine.error(text.refusedStatus(refused.get()))).now();
        }
        player.closeDialog();
        return CompletableFuture.completedFuture(null);
    }

    /** Declines, then leaves the screen. A challenge already gone has nothing left to decline. */
    private void decline(@NotNull Player player) {
        DuelScreens.actions(plugin).decline(player, challengerName);
        MenuNavigator.back(player);
    }
}
