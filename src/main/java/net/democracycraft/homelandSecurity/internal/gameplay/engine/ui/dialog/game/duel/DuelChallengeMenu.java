package net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.game.duel;

import io.papermc.paper.dialog.DialogResponseView;
import io.papermc.paper.registry.data.dialog.body.DialogBody;
import io.papermc.paper.registry.data.dialog.input.DialogInput;
import net.democracycraft.homelandSecurity.HomelandSecurity;
import net.democracycraft.homelandSecurity.api.util.PlayerNames;
import net.democracycraft.homelandSecurity.api.util.permission.HomelandSecurityPermission;
import net.democracycraft.homelandSecurity.internal.gameplay.duel.Duel;
import net.democracycraft.homelandSecurity.internal.gameplay.duel.DuelActions;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.DialogStyle;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.ScreenText;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.duel.DuelChallengeMenuConfig;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.config.duel.DuelChallengeMenuSettings;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.ButtonRole;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.ConfirmScreen;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.MenuDialogs;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.menu.StatusLine;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.MenuNavigator;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.NavigableMenu;
import net.democracycraft.homelandSecurity.internal.gameplay.engine.ui.dialog.nav.Pending;
import net.democracycraft.homelandSecurity.internal.service.DuelManager;
import net.democracycraft.homelandSecurity.internal.util.DurationUtil;
import net.kyori.adventure.text.Component;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/**
 * The duel challenge form: {@code /duel} with no name. Send Challenge does what
 * {@code /duel <player>} does. A challenge that cannot be sent shows the form again with what was
 * typed and a line saying why.
 */
public class DuelChallengeMenu extends ConfirmScreen {

    /** Duelling: this form, an incoming challenge, {@code /duel}, Home's Duel and My Status's Duel. */
    public static final HomelandSecurityPermission PERMISSION = HomelandSecurityPermission.DUEL;

    private static final String NAME_INPUT = "duel_player";

    /** The longest name a Minecraft account can have. */
    private static final int NAME_MAX_LENGTH = 16;

    private final @NotNull UUID viewer;
    private final @NotNull DuelChallengeMenuConfig text;

    /** What is in the name box. A refused challenge shows the form again with it, so the click keeps it here first. */
    private @NotNull String typedName;

    private DuelChallengeMenu(@NotNull HomelandSecurity plugin, @NotNull UUID viewer, @NotNull String typedName) {
        super(plugin);
        this.viewer = viewer;
        this.typedName = typedName;
        this.text = new DuelChallengeMenuConfig(plugin.getDuelChallengeMenuConfig(), placeholders(plugin.getDuelManager()));
    }

    /** Opens the empty form where {@code placement} says. */
    public static void open(@NotNull Player player, @NotNull HomelandSecurity plugin,
                            @NotNull MenuNavigator.Placement placement) {
        MenuNavigator.show(plugin, player, placement, Pending.now(new DuelChallengeMenu(plugin, player.getUniqueId(), "")));
    }

    private static @NotNull Map<String, String> placeholders(@NotNull DuelManager duels) {
        return Map.of(
                "%duration%", DurationUtil.format(duels.durationMillis()),
                "%expiry%", DurationUtil.format(duels.requestExpiryMillis()));
    }

    @Override
    public @NotNull NavigableMenu reopen() {
        return new DuelChallengeMenu(plugin, viewer, typedName);
    }

    /** Every way in needs the duel node: Home's Duel button, My Status and {@code /duel}. */
    @Override
    public boolean permitted(@NotNull Player player) {
        return PERMISSION.has(player);
    }

    @Override
    protected @NotNull ScreenText<?> text() {
        return text;
    }

    @Override
    protected @NotNull List<? extends @Nullable DialogBody> details(@NotNull DialogStyle style) {
        return Arrays.asList(
                currentDuel(style),
                MenuDialogs.text(style, text.text(text.settings().infoMiniMessage())),
                MenuDialogs.text(style, text.text(text.settings().ruleMiniMessage())));
    }

    @Override
    protected @NotNull List<? extends @Nullable DialogInput> inputs(@NotNull DialogStyle style) {
        return List.of(MenuDialogs.textBox(style, NAME_INPUT, text.text(text.settings().nameLabel()),
                typedName, NAME_MAX_LENGTH));
    }

    @Override
    protected @NotNull ButtonRole role() {
        return ButtonRole.ACTION;
    }

    @Override
    protected @NotNull Component confirmLabel() {
        return text.text(text.settings().sendLabel());
    }

    /** The player's own duel, when they are in one. */
    private @Nullable DialogBody currentDuel(@NotNull DialogStyle style) {
        DuelManager duels = plugin.getDuelManager();
        Optional<Duel> duel = duels.duelOf(viewer);
        if (duel.isEmpty()) {
            return null;
        }
        return MenuDialogs.text(style, text.text(text.settings().currentDuelMiniMessage(), Map.of(
                "%opponent_name%", PlayerNames.displayName(duel.get().opponentOf(viewer)),
                "%time_left%", DurationUtil.format(duels.remainingMillis(duel.get())))));
    }

    @Override
    protected @NotNull CompletableFuture<@Nullable Outcome> act(@NotNull Player player,
                                                                @NotNull DialogResponseView response) {
        DuelChallengeMenuSettings settings = text.settings();
        String name = MenuDialogs.typed(response, NAME_INPUT);
        typedName = name;
        if (name.isEmpty()) {
            return refused(text.text(settings.missingNameStatus()));
        }
        Optional<DuelActions.Refused> refused = DuelScreens.actions(plugin).challenge(player, name);
        if (refused.isPresent()) {
            return refused(text.refusedStatus(refused.get()));
        }
        Player target = plugin.getServer().getPlayerExact(name);
        String targetName = target == null ? name : PlayerNames.displayName(target.getUniqueId());
        return Outcome.done(StatusLine.ok(text.text(settings.sentStatus(), Map.of("%player_name%", targetName)))).now();
    }

    private static @NotNull CompletableFuture<@Nullable Outcome> refused(@NotNull Component reason) {
        return Outcome.refused(StatusLine.error(reason)).now();
    }
}
